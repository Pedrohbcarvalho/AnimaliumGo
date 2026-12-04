package teste.lucasvegi.pokemongooffline.Model;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

// Sorteio de aparições feito no próprio aparelho, com os dados guardados pelo DadosDoJogo.
// Urna ponderada em camadas, na mesma ordem usada antes no servidor:
//   1. hora solar -> período do dia -> hábito exigido
//   2. habitat: +1 ticket para cada espécie com uma zona contendo o ponto
//   3. VGI: +1 ticket por relato aprovado na área de ±2,5 km ao redor do ponto
//   4. filtro: sai quem não tem o hábito do período
//   5. chuva: se estiver chovendo no ponto, as espécies favorecidas pela chuva têm os tickets
//      multiplicados por MULTIPLICADOR_CHUVA
//   6. eventos ativos no ponto: VAGAS_GARANTIDAS_EVENTO vagas só para as espécies do evento
//      e os tickets delas multiplicados (taxa/100) na urna geral
//   7. sorteio ponderado com reposição
//
// A catalogação continua sendo validada no servidor (CaptureService), com o relógio dele: um
// animal sorteado indevidamente (app alterado ou relógio do celular errado) é recusado lá.
//
// Classe em Java puro (sem android.*): os logs saem pela interface Registro, assim ela pode
// ser testada com JUnit sem simular o Android. Quem chama passa msg -> Log.d("SPAWN_LOCAL", msg).
// As mesmas regras estão no backend (src/services/regrasAparicao.ts) e no painel web
// (frontend/src/entities/event/model/drawPreview.ts): se mudar aqui, mude lá.
public final class SorteioDeAparicoes {

    public interface Registro {
        void log(String msg);
    }

    // Lista também os rejeitados e o motivo de cada um (não custa consultas: é tudo em memória)
    public static final boolean LOG_DETALHADO = true;

    // Meia-largura do quadrado de influência de um relato VGI aprovado (quadrado de 5 km de lado)
    public static final double VGI_RAIO_METROS = 2500;
    private static final double METROS_POR_GRAU_LAT = 111320;

    public static final int VAGAS_GARANTIDAS_EVENTO = 3;

    // Chovendo, as espécies favorecidas pela chuva ganham o dobro de tickets
    public static final double MULTIPLICADOR_CHUVA = 2;

    private static final Random RANDOM = new Random();

    private SorteioDeAparicoes() {
    }

    // Entrada da urna: a espécie e quantos tickets ela tem (pode ser fracionário com o boost)
    private static final class Entrada {
        final Animal animal;
        double tickets;

        Entrada(Animal animal, double tickets) {
            this.animal = animal;
            this.tickets = tickets;
        }
    }

    public static List<Animal> sortear(double lat, double lng, int quantidade, long agoraMs,
                                       boolean chovendo, List<Animal> animais, List<Evento> eventos,
                                       List<RelatoAprovado> relatos, Registro log) {
        double hora = horaSolar(lng, agoraMs);
        String periodo = periodoDoDia(hora);
        String habito = habitoDoPeriodo(periodo);
        log.log(String.format(Locale.US, "Entrada: lat=%.5f lng=%.5f | hora solar=%.2f (relógio do aparelho) | período=%s -> exige %s",
                lat, lng, hora, periodo, habito));

        Map<Integer, Animal> catalogo = new HashMap<>();
        for (Animal a : animais) catalogo.put(a.getId(), a);

        Map<Integer, Entrada> urna = new LinkedHashMap<>();
        adicionarHabitat(urna, lat, lng, animais, log);
        adicionarVgi(urna, lat, lng, relatos, catalogo, log);
        filtrarPorHabito(urna, habito, log);
        aplicarChuva(urna, chovendo, log);
        // FUTURO: aplicar sazonalidade/migração aqui, multiplicando ou filtrando tickets

        Map<Integer, Entrada> evento = carregarEvento(lat, lng, agoraMs, eventos, catalogo, log);
        if (evento.isEmpty()) return sortearDaUrna(urna, quantidade, log);

        // O evento libera local e horário: as espécies dele entram mesmo fora do habitat/hábito
        int garantidos = Math.min(VAGAS_GARANTIDAS_EVENTO, quantidade);
        log.log("Evento - urna das " + garantidos + " vaga(s) garantida(s): " + descrever(evento));
        aplicarBoostEvento(urna, evento, log);

        List<Animal> sorteados = new ArrayList<>();
        sorteados.addAll(sortearDaUrna(evento, garantidos, log));
        sorteados.addAll(sortearDaUrna(urna, quantidade - garantidos, log));
        // As vagas garantidas não ficam sempre no começo da lista
        Collections.shuffle(sorteados, RANDOM);
        return sorteados;
    }

    // -------------------------------------------------------------------------------------------
    // Horário
    // -------------------------------------------------------------------------------------------

    // Hora solar local = hora UTC + longitude/15, normalizada para 0–24. A normalização é
    // necessária porque o % do Java mantém o sinal: em Minas (lng ≈ -42,9), entre 21h e 0h de
    // Brasília a conta dá negativa (ex.: -1,5) e cairia no período errado sem ela.
    public static double horaSolar(double lng, long agoraMs) {
        long minutosUtcNoDia = (agoraMs / 60000L) % (24L * 60L);
        double horaUtc = minutosUtcNoDia / 60.0;
        return (((horaUtc + lng / 15.0) % 24) + 24) % 24;
    }

    public static String periodoDoDia(double hora) {
        if (hora >= 5 && hora < 7) return "Amanhecer";
        if (hora >= 7 && hora < 17) return "Dia";
        if (hora >= 17 && hora < 19) return "Entardecer";
        return "Noite";
    }

    public static String habitoDoPeriodo(String periodo) {
        switch (periodo) {
            case "Dia": return "Diurno";
            case "Noite": return "Noturno";
            default: return "Crepuscular"; // Amanhecer e Entardecer
        }
    }

    // Aceita "Diurno/Noturno", "diurno, crepuscular" etc. (ignora maiúsculas e acentos)
    public static boolean temHabito(String habitoDoAnimal, String habito) {
        String normalizado = Normalizer.normalize(habitoDoAnimal != null ? habitoDoAnimal : "", Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return normalizado.contains(habito.toLowerCase(Locale.ROOT));
    }

    // -------------------------------------------------------------------------------------------
    // Camadas da urna
    // -------------------------------------------------------------------------------------------

    // Camada 1: habitats oficiais — 1 ticket por espécie, mesmo com zonas sobrepostas
    private static void adicionarHabitat(Map<Integer, Entrada> urna, double lat, double lng,
                                         List<Animal> animais, Registro log) {
        List<String> rejeitados = new ArrayList<>();
        for (Animal a : animais) {
            List<Evento.Retangulo> zonas = a.getRetangulos();
            if (contemPonto(zonas, lat, lng)) {
                urna.put(a.getId(), new Entrada(a, 1));
            } else if (zonas.isEmpty()) {
                rejeitados.add(a.getNomePopular() + "(sem zona cadastrada)");
            } else {
                rejeitados.add(a.getNomePopular() + "(ponto fora das " + zonas.size() + " zona(s))");
            }
        }
        log.log("Região - puxados: " + urna.size() + " espécie(s) com o ponto dentro de uma zona -> "
                + (urna.isEmpty() ? "nenhuma" : descrever(urna)));
        if (LOG_DETALHADO) {
            log.log("Região - rejeitados (" + rejeitados.size() + "): " + juntar(rejeitados));
        }
    }

    // Camada 2: VGI — +1 ticket por relato aprovado próximo (vários relatos somam)
    private static void adicionarVgi(Map<Integer, Entrada> urna, double lat, double lng,
                                     List<RelatoAprovado> relatos, Map<Integer, Animal> catalogo,
                                     Registro log) {
        double dLat = VGI_RAIO_METROS / METROS_POR_GRAU_LAT;
        double dLng = dLat / Math.cos(Math.toRadians(lat));

        List<String> puxados = new ArrayList<>();
        int foraDaArea = 0;
        for (RelatoAprovado r : relatos) {
            boolean dentro = Math.abs(r.getLatitude() - lat) <= dLat && Math.abs(r.getLongitude() - lng) <= dLng;
            if (!dentro) {
                foraDaArea++;
                continue;
            }
            Animal animal = catalogo.get(r.getIdAnimalSugerido());
            if (animal == null) {
                // Espécie apagada depois que os relatos foram baixados: some na próxima atualização
                if (LOG_DETALHADO) {
                    log.log("VGI - relato #" + r.getIdReport() + " ignorado: espécie " + r.getIdAnimalSugerido() + " não está no catálogo guardado");
                }
                continue;
            }
            Entrada e = urna.get(animal.getId());
            if (e == null) {
                e = new Entrada(animal, 0);
                urna.put(animal.getId(), e);
            }
            e.tickets++;
            double km = distanciaMetros(lat, lng, r.getLatitude(), r.getLongitude()) / 1000.0;
            puxados.add(String.format(Locale.US, "%s(+1, relato #%d a %.1f km)", animal.getNomePopular(), r.getIdReport(), km));
        }

        log.log("VGI - puxados: " + puxados.size() + " relato(s) aprovado(s) na área de ±2,5 km -> " + juntar(puxados));
        if (LOG_DETALHADO) {
            log.log("VGI - rejeitados por distância: " + foraDaArea + " relato(s) aprovado(s) fora da área de ±2,5 km");
        }
    }

    // Filtro: mantém só as espécies com o hábito do período atual
    private static void filtrarPorHabito(Map<Integer, Entrada> urna, String habito, Registro log) {
        log.log("Urna antes do filtro de hábito: " + (urna.isEmpty() ? "vazia" : descrever(urna)));

        List<String> removidos = new ArrayList<>();
        java.util.Iterator<Entrada> it = urna.values().iterator();
        while (it.hasNext()) {
            Animal a = it.next().animal;
            if (!temHabito(a.getHabito(), habito)) {
                removidos.add(a.getNomePopular() + "[" + (a.getHabito() != null ? a.getHabito() : "sem hábito") + "]");
                it.remove();
            }
        }

        log.log("Hábito - rejeitados por não serem " + habito + " neste horário: " + juntar(removidos));
        log.log("Urna final: " + (urna.isEmpty() ? "vazia" : descrever(urna))
                + " | total de tickets=" + formatar(totalTickets(urna)));
    }

    // Chuva: dobra os tickets das espécies favorecidas pela chuva que estão na urna
    private static void aplicarChuva(Map<Integer, Entrada> urna, boolean chovendo, Registro log) {
        if (!chovendo) {
            log.log("Chuva - não está chovendo no ponto: tickets sem alteração");
            return;
        }
        List<String> favorecidas = new ArrayList<>();
        for (Entrada e : urna.values()) {
            if (e.animal.isFavorecidoPelaChuva()) {
                e.tickets *= MULTIPLICADOR_CHUVA;
                favorecidas.add(e.animal.getNomePopular() + "(" + formatar(e.tickets) + ")");
            }
        }
        log.log("Chuva - chovendo no ponto: tickets ×" + formatar(MULTIPLICADOR_CHUVA)
                + " para " + juntar(favorecidas));
    }

    // Espécies dos eventos ativos que cobrem o ponto (ou globais, sem zonas). Espécie em mais de
    // um evento fica com o maior multiplicador. Os tickets da entrada guardam o multiplicador.
    private static Map<Integer, Entrada> carregarEvento(double lat, double lng, long agoraMs,
                                                        List<Evento> eventos, Map<Integer, Animal> catalogo,
                                                        Registro log) {
        Map<Integer, Entrada> evento = new LinkedHashMap<>();
        Set<String> nomes = new LinkedHashSet<>();

        for (Evento ev : eventos) {
            long inicio = ev.getInicioMs();
            long fim = ev.getFimMs();
            if (inicio < 0 || fim < 0) {
                if (LOG_DETALHADO) {
                    log.log("Evento - \"" + ev.getNome() + "\"(#" + ev.getIdEvento() + ") ignorado: data em formato inesperado");
                }
                continue;
            }
            boolean ativo = inicio <= agoraMs && agoraMs <= fim;
            boolean cobre = ev.getRetangulos().isEmpty() || contemPonto(ev.getRetangulos(), lat, lng);
            if (!ativo || !cobre || ev.getAnimais() == null) continue;

            for (Evento.EventoAnimal ea : ev.getAnimais()) {
                Animal animal = catalogo.get(ea.getIdAnimal());
                if (animal == null) animal = ea.getAnimal();
                if (animal == null) continue;

                double multiplicador = multiplicadorDaTaxa(ea.getTaxaAparicao());
                Entrada atual = evento.get(animal.getId());
                if (atual == null || multiplicador > atual.tickets) {
                    evento.put(animal.getId(), new Entrada(animal, multiplicador));
                }
                nomes.add("\"" + ev.getNome() + "\"(#" + ev.getIdEvento() + ")");
            }
        }

        if (!evento.isEmpty()) {
            List<String> especies = new ArrayList<>();
            for (Entrada e : evento.values()) {
                especies.add(e.animal.getNomePopular() + "(" + formatar(e.tickets) + "×)");
            }
            log.log("Evento - ativo(s) no ponto: " + juntar(new ArrayList<>(nomes)) + " -> espécies: " + juntar(especies));
        } else if (LOG_DETALHADO) {
            log.log("Evento - nenhum evento ativo cobrindo o ponto");
        }
        return evento;
    }

    // Boost: cada espécie do evento entra na urna geral (1 ticket base se ainda não estava)
    // e tem os tickets multiplicados — mais chance, mas sem garantia, nas vagas restantes.
    private static void aplicarBoostEvento(Map<Integer, Entrada> urna, Map<Integer, Entrada> evento, Registro log) {
        for (Entrada ev : evento.values()) {
            Entrada e = urna.get(ev.animal.getId());
            if (e == null) {
                e = new Entrada(ev.animal, 1);
                urna.put(ev.animal.getId(), e);
            }
            e.tickets *= ev.tickets;
        }
        log.log("Evento - urna geral com boost: " + descrever(urna)
                + " | total de tickets=" + formatar(totalTickets(urna)));
    }

    // Taxa -> multiplicador de tickets: 100 = 1× ... 10000 = 100× (limite do painel). Valor inválido ou abaixo de 100 vira 1×.
    public static double multiplicadorDaTaxa(double taxa) {
        if (Double.isNaN(taxa) || Double.isInfinite(taxa)) return 1;
        return Math.max(1, taxa / 100.0);
    }

    // -------------------------------------------------------------------------------------------
    // Sorteio
    // -------------------------------------------------------------------------------------------

    // Sorteio ponderado pelos tickets, com reposição
    private static List<Animal> sortearDaUrna(Map<Integer, Entrada> urna, int quantidade, Registro log) {
        List<Animal> sorteados = new ArrayList<>();
        if (quantidade <= 0) return sorteados;

        List<Entrada> entradas = new ArrayList<>(urna.values());
        double total = totalTickets(urna);
        if (total <= 0) {
            log.log("Urna vazia: nenhum animal sorteado.");
            return sorteados;
        }

        for (int i = 0; i < quantidade; i++) {
            double r = RANDOM.nextDouble() * total;
            Entrada escolhida = entradas.get(entradas.size() - 1);
            for (Entrada e : entradas) {
                r -= e.tickets;
                if (r < 0) {
                    escolhida = e;
                    break;
                }
            }
            sorteados.add(escolhida.animal);
        }

        List<String> nomes = new ArrayList<>();
        for (Animal a : sorteados) nomes.add(a.getNomePopular());
        log.log("Sorteados (" + quantidade + "): " + juntar(nomes));
        return sorteados;
    }

    // -------------------------------------------------------------------------------------------
    // Auxiliares
    // -------------------------------------------------------------------------------------------

    private static boolean contemPonto(List<Evento.Retangulo> zonas, double lat, double lng) {
        for (Evento.Retangulo z : zonas) {
            if (z.getLatSw() <= lat && lat <= z.getLatNe() && z.getLngSw() <= lng && lng <= z.getLngNe()) {
                return true;
            }
        }
        return false;
    }

    // Distância aproximada em metros (só para o log; mesma escala do quadrado do VGI)
    private static double distanciaMetros(double lat1, double lng1, double lat2, double lng2) {
        double dy = (lat2 - lat1) * METROS_POR_GRAU_LAT;
        double dx = (lng2 - lng1) * METROS_POR_GRAU_LAT * Math.cos(Math.toRadians(lat1));
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static double totalTickets(Map<Integer, Entrada> urna) {
        double total = 0;
        for (Entrada e : urna.values()) total += e.tickets;
        return total;
    }

    private static String descrever(Map<Integer, Entrada> urna) {
        List<String> partes = new ArrayList<>();
        for (Entrada e : urna.values()) {
            partes.add(e.animal.getNomePopular() + "(" + formatar(e.tickets) + ")");
        }
        return juntar(partes);
    }

    private static String juntar(List<String> partes) {
        if (partes.isEmpty()) return "nenhum";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < partes.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(partes.get(i));
        }
        return sb.toString();
    }

    // Tickets podem ser fracionários com o boost (ex.: 2.5): mostra "2" ou "2.5", nunca "2.50000001"
    private static String formatar(double n) {
        double arredondado = Math.round(n * 100) / 100.0;
        if (arredondado == Math.rint(arredondado)) return String.valueOf((long) arredondado);
        return String.valueOf(arredondado);
    }
}
