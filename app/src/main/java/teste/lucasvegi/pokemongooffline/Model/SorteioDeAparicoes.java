package teste.lucasvegi.pokemongooffline.Model;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

// Sorteio de aparições feito no próprio aparelho, com os dados guardados pelo DadosDoJogo.
// Urna ponderada em camadas:
//   1. hora solar -> período do dia -> hábito exigido
//   2. eventos ativos no ponto: espécies "fixas" do evento (só lidas aqui; não mexem na urna)
//   3. habitat: +1 ticket para cada espécie com uma zona contendo o ponto
//   4. VGI: +1 ticket por relato aprovado na área de ±2,5 km ao redor do ponto
//   5. filtro: sai quem não tem o hábito do período
//   6. chuva: se estiver chovendo no ponto, as espécies favorecidas pela chuva têm os tickets
//      multiplicados por MULTIPLICADOR_CHUVA
//   7. evento: VAGAS_GARANTIDAS_EVENTO vagas só para as espécies do evento e os tickets delas
//      multiplicados (taxa/100) na urna geral
//   8. sorteio ponderado com reposição (roleta)
//
// A catalogação continua sendo validada no servidor (CaptureService), com o relógio dele: um
// animal sorteado indevidamente (app alterado ou relógio do celular errado) é recusado lá.
//
// Classe em Java puro (sem android.*): os logs saem pela interface Registro, assim ela pode
// ser testada com JUnit sem simular o Android. Quem chama passa msg -> Log.d("SPAWN_LOCAL", msg).
// Cada chamada de log é UMA linha do relatório (o Logcat corta mensagens longas). O relatório
// sai em etapas numeradas, pensado para ser lido/explicado em voz alta (filtro tag:SPAWN_LOCAL).
// As mesmas regras estão no backend (src/services/regrasAparicao.ts) e no painel web
// (frontend/src/entities/event/model/drawPreview.ts): se mudar aqui, mude lá.
public final class SorteioDeAparicoes {

    public interface Registro {
        void log(String msg);
    }

    // Lista também os rejeitados (com o motivo) e cada giro da roleta. É tudo em memória: não custa consultas.
    public static final boolean LOG_DETALHADO = true;

    // Meia-largura do quadrado de influência de um relato VGI aprovado (quadrado de 5 km de lado)
    public static final double VGI_RAIO_METROS = 2500;
    private static final double METROS_POR_GRAU_LAT = 111320;

    public static final int VAGAS_GARANTIDAS_EVENTO = 3;

    // Chovendo, as espécies favorecidas pela chuva ganham o dobro de tickets
    public static final double MULTIPLICADOR_CHUVA = 2;

    private static final Random RANDOM = new Random();

    // Numera os sorteios no log ("ciclo #3"), para facilitar apontar um deles na apresentação
    private static final AtomicInteger CICLO = new AtomicInteger();

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final int LARGURA = 72;     // largura das molduras e separadores
    private static final String RECUO = "   ";  // recuo do conteúdo de cada etapa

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

        cabecalho(log, "SORTEIO DE APARIÇÕES  ·  ciclo #" + CICLO.incrementAndGet()
                + "  ·  " + new SimpleDateFormat("HH:mm:ss", PT_BR).format(new Date(agoraMs)));

        etapa(log, 0, "CONTEXTO DO JOGADOR",
                "o resultado depende de onde o jogador está, da hora e do tempo");
        item(log, "Posição", String.format(Locale.US, "%.5f, %.5f", lat, lng));
        item(log, "Hora solar", decimal(hora, 2) + " h  (relógio do aparelho + longitude/15)");
        item(log, "Período do dia", periodo + "  →  hábito exigido: " + habito.toUpperCase(PT_BR));
        item(log, "Chuva no ponto", (chovendo ? "SIM" : "NÃO") + "  (Open-Meteo)");
        item(log, "Dados no aparelho", animais.size() + " espécies · " + eventos.size() + " eventos · "
                + relatos.size() + " relatos VGI aprovados");
        item(log, "Vagas no mapa", quantidade + " animais");

        Map<Integer, Animal> catalogo = new HashMap<>();
        for (Animal a : animais) catalogo.put(a.getId(), a);

        // Etapa 1: só lê os eventos (não mexe na urna nem no RANDOM), por isso pode vir primeiro
        Map<Integer, Entrada> evento = carregarEvento(lat, lng, agoraMs, quantidade, eventos, catalogo, log);

        Map<Integer, Entrada> urna = new LinkedHashMap<>();
        adicionarHabitat(urna, lat, lng, animais, log);       // Etapa 2
        adicionarVgi(urna, lat, lng, relatos, catalogo, log); // Etapa 3
        filtrarPorHabito(urna, periodo, habito, log);         // Etapa 4
        aplicarChuva(urna, chovendo, log);                    // Etapa 5
        // FUTURO: aplicar sazonalidade/migração aqui, multiplicando ou filtrando tickets

        List<Animal> sorteados = new ArrayList<>();
        if (evento.isEmpty()) {
            etapa(log, 6, "BOOST DO EVENTO", "espécies de evento ganham mais chance nas vagas gerais");
            log.log(RECUO + "Nenhum evento ativo no ponto: urna sem alteração");

            etapa(log, 7, "URNA FINAL E CHANCES",
                    "cada ticket é uma fatia da roleta; mais tickets = fatia maior = mais chance");
            tabela(log, "Urna geral · " + quantidade + " vaga(s)", urna);

            etapa(log, 8, "SORTEIO (ROLETA COM REPOSIÇÃO)",
                    "a cada giro sai um número entre 0 e o total; a fatia onde ele cai é a espécie sorteada");
            sorteados.addAll(sortearDaUrna(urna, quantidade, "Urna geral", log));
        } else {
            // O evento libera local e horário: as espécies dele entram mesmo fora do habitat/hábito
            int garantidos = Math.min(VAGAS_GARANTIDAS_EVENTO, quantidade);
            aplicarBoostEvento(urna, evento, log);            // Etapa 6

            etapa(log, 7, "URNA FINAL E CHANCES",
                    "cada ticket é uma fatia da roleta; mais tickets = fatia maior = mais chance");
            tabela(log, "Urna A · vagas garantidas do evento · " + garantidos + " vaga(s)", evento);
            log.log(" ");
            tabela(log, "Urna B · vagas gerais · " + (quantidade - garantidos) + " vaga(s)", urna);

            etapa(log, 8, "SORTEIO (ROLETA COM REPOSIÇÃO)",
                    "a cada giro sai um número entre 0 e o total; a fatia onde ele cai é a espécie sorteada");
            sorteados.addAll(sortearDaUrna(evento, garantidos, "Urna A (evento)", log));
            sorteados.addAll(sortearDaUrna(urna, quantidade - garantidos, "Urna B (geral)", log));
            // As vagas garantidas não ficam sempre no começo da lista
            Collections.shuffle(sorteados, RANDOM);
        }

        log.log(" ");
        log.log(RECUO + "▷ Resultado do ciclo (" + sorteados.size() + "): " + contarPorEspecie(sorteados));
        if (!evento.isEmpty()) {
            log.log(RECUO + "  (ordem embaralhada: as vagas do evento não ficam sempre no começo)");
        }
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
    // Etapas
    // -------------------------------------------------------------------------------------------

    // Etapa 1: espécies dos eventos ativos que cobrem o ponto (ou globais, sem zonas). Espécie em
    // mais de um evento fica com o maior multiplicador. Os tickets da entrada guardam o multiplicador.
    private static Map<Integer, Entrada> carregarEvento(double lat, double lng, long agoraMs, int quantidade,
                                                        List<Evento> eventos, Map<Integer, Animal> catalogo,
                                                        Registro log) {
        etapa(log, 1, "EVENTOS ATIVOS (ANIMAIS FIXOS)",
                "espécies de evento têm vagas garantidas e ignoram habitat e horário");

        Map<Integer, Entrada> evento = new LinkedHashMap<>();
        int recusados = 0;
        SimpleDateFormat data = new SimpleDateFormat("dd/MM HH:mm", PT_BR);

        for (Evento ev : eventos) {
            String nome = "\"" + ev.getNome() + "\" (#" + ev.getIdEvento() + ")";
            long inicio = ev.getInicioMs();
            long fim = ev.getFimMs();

            String motivo = null;
            if (inicio < 0 || fim < 0) {
                motivo = "data em formato inesperado (ignorado)";
            } else if (agoraMs < inicio) {
                motivo = "ainda não começou (início " + data.format(new Date(inicio)) + ")";
            } else if (agoraMs > fim) {
                motivo = "já terminou (fim " + data.format(new Date(fim)) + ")";
            } else if (!ev.getRetangulos().isEmpty() && !contemPonto(ev.getRetangulos(), lat, lng)) {
                motivo = "ativo, mas a área do evento não cobre o jogador";
            } else if (ev.getAnimais() == null || ev.getAnimais().isEmpty()) {
                motivo = "ativo, mas sem espécies cadastradas";
            }
            if (motivo != null) {
                recusados++;
                if (LOG_DETALHADO) log.log(RECUO + "✘ " + nome + " — " + motivo);
                continue;
            }

            log.log(RECUO + "✔ " + nome + " — ativo e cobre o jogador"
                    + (ev.getRetangulos().isEmpty() ? " (evento global)" : ""));
            for (Evento.EventoAnimal ea : ev.getAnimais()) {
                Animal animal = catalogo.get(ea.getIdAnimal());
                if (animal == null) animal = ea.getAnimal();
                if (animal == null) {
                    log.log(RECUO + "     • espécie #" + ea.getIdAnimal() + " fora do catálogo guardado (ignorada)");
                    continue;
                }

                double multiplicador = multiplicadorDaTaxa(ea.getTaxaAparicao());
                Entrada atual = evento.get(animal.getId());
                String obs = "";
                if (atual == null || multiplicador > atual.tickets) {
                    evento.put(animal.getId(), new Entrada(animal, multiplicador));
                } else {
                    obs = "  (já está em outro evento com ×" + formatar(atual.tickets) + ": fica o maior)";
                }
                log.log(RECUO + "     • " + pontilhado(animal.getNomePopular(), 28)
                        + " taxa " + formatar(ea.getTaxaAparicao()) + " → ×" + formatar(multiplicador) + obs);
            }
        }

        if (evento.isEmpty()) {
            log.log(RECUO + "→ Nenhum evento ativo no ponto"
                    + (recusados > 0 ? " (" + recusados + " evento(s) recusado(s))" : "")
                    + ": as " + quantidade + " vagas vão para a urna geral");
        } else {
            log.log(RECUO + "→ " + evento.size() + " espécie(s) fixa(s) · "
                    + Math.min(VAGAS_GARANTIDAS_EVENTO, quantidade) + " de " + quantidade + " vagas garantidas");
        }
        return evento;
    }

    // Etapa 2: habitats oficiais — 1 ticket por espécie, mesmo com zonas sobrepostas
    private static void adicionarHabitat(Map<Integer, Entrada> urna, double lat, double lng,
                                         List<Animal> animais, Registro log) {
        etapa(log, 2, "REGIÃO (ZONA DE HABITAT)",
                "só entra quem tem uma zona de habitat (retângulo no mapa) contendo o jogador");

        List<String> puxados = new ArrayList<>();
        List<String> rejeitados = new ArrayList<>();
        for (Animal a : animais) {
            List<Evento.Retangulo> zonas = a.getRetangulos();
            if (contemPonto(zonas, lat, lng)) {
                urna.put(a.getId(), new Entrada(a, 1));
                puxados.add(a.getNomePopular());
            } else if (zonas.isEmpty()) {
                rejeitados.add(a.getNomePopular() + " (sem zona cadastrada)");
            } else {
                rejeitados.add(a.getNomePopular() + (zonas.size() == 1 ? " (fora da sua zona)" : " (fora das " + zonas.size() + " zonas)"));
            }
        }

        log.log(RECUO + "✔ " + puxados.size() + " de " + animais.size() + " espécies → 1 ticket cada:");
        listar(log, puxados);
        if (LOG_DETALHADO) {
            log.log(RECUO + "✘ " + rejeitados.size() + " rejeitada(s):");
            listar(log, rejeitados);
        }
    }

    // Etapa 3: VGI — +1 ticket por relato aprovado próximo (vários relatos somam)
    private static void adicionarVgi(Map<Integer, Entrada> urna, double lat, double lng,
                                     List<RelatoAprovado> relatos, Map<Integer, Animal> catalogo,
                                     Registro log) {
        etapa(log, 3, "RELATOS VGI APROVADOS (±2,5 km)",
                "cada relato aprovado perto do jogador dá +1 ticket à espécie (pode trazê-la de fora do habitat)");

        double dLat = VGI_RAIO_METROS / METROS_POR_GRAU_LAT;
        double dLng = dLat / Math.cos(Math.toRadians(lat));

        int dentroDaArea = 0;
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
                    log.log(RECUO + "  • relato #" + r.getIdReport() + " ignorado: espécie #"
                            + r.getIdAnimalSugerido() + " não está no catálogo guardado");
                }
                continue;
            }
            Entrada e = urna.get(animal.getId());
            boolean nova = e == null;
            if (nova) {
                e = new Entrada(animal, 0);
                urna.put(animal.getId(), e);
            }
            e.tickets++;
            dentroDaArea++;
            double km = distanciaMetros(lat, lng, r.getLatitude(), r.getLongitude()) / 1000.0;
            log.log(RECUO + "  • " + pontilhado(animal.getNomePopular(), 28) + " relato #" + r.getIdReport()
                    + " a " + decimal(km, 1) + " km → +1 (agora " + formatar(e.tickets) + ")"
                    + (nova ? "  ★ entrou só pelo VGI" : ""));
        }

        if (dentroDaArea == 0) log.log(RECUO + "Nenhum relato aprovado perto do jogador");
        log.log(RECUO + "→ " + dentroDaArea + " relato(s) somado(s)"
                + (LOG_DETALHADO ? " · " + foraDaArea + " fora da área" : ""));
    }

    // Etapa 4: mantém só as espécies com o hábito do período atual
    private static void filtrarPorHabito(Map<Integer, Entrada> urna, String periodo, String habito, Registro log) {
        etapa(log, 4, "HÁBITO (DIURNO / NOTURNO / CREPUSCULAR)",
                "no período \"" + periodo + "\" só ficam espécies de hábito " + habito.toUpperCase(PT_BR));

        int antes = urna.size();
        List<String> removidos = new ArrayList<>();
        java.util.Iterator<Entrada> it = urna.values().iterator();
        while (it.hasNext()) {
            Animal a = it.next().animal;
            if (!temHabito(a.getHabito(), habito)) {
                removidos.add(a.getNomePopular() + " [" + (a.getHabito() != null ? a.getHabito() : "sem hábito") + "]");
                it.remove();
            }
        }

        log.log(RECUO + "Antes: " + antes + " espécie(s)  →  depois: " + urna.size() + " espécie(s)");
        log.log(RECUO + "✔ Mantidas (tickets):");
        listar(log, descrever(urna));
        log.log(RECUO + "✘ Removidas (" + removidos.size() + "):");
        listar(log, removidos);
    }

    // Etapa 5: chuva dobra os tickets das espécies favorecidas pela chuva que estão na urna
    private static void aplicarChuva(Map<Integer, Entrada> urna, boolean chovendo, Registro log) {
        etapa(log, 5, "CHUVA",
                "chovendo no ponto, espécies favorecidas pela chuva têm os tickets ×" + formatar(MULTIPLICADOR_CHUVA));
        if (!chovendo) {
            log.log(RECUO + "Não está chovendo no ponto: nenhum ticket muda");
            return;
        }
        int favorecidas = 0;
        for (Entrada e : urna.values()) {
            if (e.animal.isFavorecidoPelaChuva()) {
                double antes = e.tickets;
                e.tickets *= MULTIPLICADOR_CHUVA;
                favorecidas++;
                log.log(RECUO + "  • " + pontilhado(e.animal.getNomePopular(), 28) + " "
                        + formatar(antes) + " → " + formatar(e.tickets) + " tickets (×" + formatar(MULTIPLICADOR_CHUVA) + ")");
            }
        }
        if (favorecidas == 0) log.log(RECUO + "Chovendo, mas nenhuma espécie da urna é favorecida pela chuva");
    }

    // Etapa 6: cada espécie do evento entra na urna geral (1 ticket base se ainda não estava) e tem
    // os tickets multiplicados — mais chance, mas sem garantia, nas vagas restantes
    private static void aplicarBoostEvento(Map<Integer, Entrada> urna, Map<Integer, Entrada> evento, Registro log) {
        etapa(log, 6, "BOOST DO EVENTO",
                "além das vagas garantidas, as espécies do evento ganham mais chance nas vagas gerais");
        for (Entrada ev : evento.values()) {
            Entrada e = urna.get(ev.animal.getId());
            boolean nova = e == null;
            if (nova) {
                e = new Entrada(ev.animal, 1);
                urna.put(ev.animal.getId(), e);
            }
            double antes = e.tickets;
            e.tickets *= ev.tickets;
            log.log(RECUO + "  • " + pontilhado(ev.animal.getNomePopular(), 28) + " "
                    + formatar(antes) + " → " + formatar(e.tickets) + " tickets (×" + formatar(ev.tickets) + ")"
                    + (nova ? "  ★ entrou pelo evento (fora do habitat/hábito)" : ""));
        }
    }

    // Taxa -> multiplicador de tickets: 100 = 1× ... 10000 = 100× (limite do painel). Valor inválido ou abaixo de 100 vira 1×.
    public static double multiplicadorDaTaxa(double taxa) {
        if (Double.isNaN(taxa) || Double.isInfinite(taxa)) return 1;
        return Math.max(1, taxa / 100.0);
    }

    // -------------------------------------------------------------------------------------------
    // Sorteio
    // -------------------------------------------------------------------------------------------

    // Etapa 7: tabela da roleta — tickets, faixa de cada espécie e chance em um giro
    private static void tabela(Registro log, String titulo, Map<Integer, Entrada> urna) {
        log.log(RECUO + titulo);
        double total = totalTickets(urna);
        if (urna.isEmpty() || total <= 0) {
            log.log(RECUO + "  (urna vazia)");
            return;
        }
        log.log(RECUO + String.format(PT_BR, "%-28s %8s   %-17s %11s", "Espécie", "Tickets", "Faixa da roleta", "Chance/giro"));
        log.log(RECUO + repetir('─', 68));
        double inicio = 0;
        for (Entrada e : urna.values()) {
            double fim = inicio + e.tickets;
            log.log(RECUO + String.format(PT_BR, "%-28s %8s   %-17s %9s %%",
                    cortar(e.animal.getNomePopular(), 28), formatar(e.tickets),
                    formatar(inicio) + " – " + formatar(fim), decimal(100 * e.tickets / total, 1)));
            inicio = fim;
        }
        log.log(RECUO + repetir('─', 68));
        log.log(RECUO + String.format(PT_BR, "%-28s %8s", "Total", formatar(total)));
    }

    // Etapa 8: sorteio ponderado pelos tickets, com reposição. A ordem das chamadas ao RANDOM é a
    // mesma de sempre; o log só mostra o número sorteado em cada giro.
    private static List<Animal> sortearDaUrna(Map<Integer, Entrada> urna, int quantidade, String nome, Registro log) {
        List<Animal> sorteados = new ArrayList<>();
        if (quantidade <= 0) return sorteados;

        log.log(RECUO + nome + " · " + quantidade + " giro(s)");
        List<Entrada> entradas = new ArrayList<>(urna.values());
        double total = totalTickets(urna);
        if (total <= 0) {
            log.log(RECUO + "  Urna vazia: nenhum animal sorteado aqui");
            return sorteados;
        }

        for (int i = 0; i < quantidade; i++) {
            double numero = RANDOM.nextDouble() * total;
            double r = numero;
            Entrada escolhida = entradas.get(entradas.size() - 1);
            for (Entrada e : entradas) {
                r -= e.tickets;
                if (r < 0) {
                    escolhida = e;
                    break;
                }
            }
            sorteados.add(escolhida.animal);
            if (LOG_DETALHADO) {
                int digitos = String.valueOf(quantidade).length();
                log.log(RECUO + String.format(PT_BR, "  Giro %" + digitos + "d/%d ... nº %6s de 0 – %s  →  %s",
                        i + 1, quantidade, decimal(numero, 2), formatar(total), escolhida.animal.getNomePopular()));
            }
        }
        return sorteados;
    }

    // -------------------------------------------------------------------------------------------
    // Formatação do relatório (pacote: a fachada usa para a etapa final, a posição no mapa)
    // -------------------------------------------------------------------------------------------

    static void cabecalho(Registro log, String titulo) {
        log.log(" ");
        log.log("╔" + repetir('═', LARGURA) + "╗");
        log.log("║" + centralizar(titulo, LARGURA) + "║");
        log.log("╚" + repetir('═', LARGURA) + "╝");
    }

    static void rodape(Registro log, String texto) {
        log.log(" ");
        log.log("╚" + centralizar("  " + texto + "  ", LARGURA, '═') + "╝");
        log.log(" ");
    }

    // Título da etapa + uma linha explicando a regra
    static void etapa(Registro log, int numero, String titulo, String porQue) {
        log.log(" ");
        log.log("▶ ETAPA " + numero + " · " + titulo);
        log.log(RECUO + "Por quê: " + porQue);
        log.log(" ");
    }

    // "Rótulo ........ valor"
    static void item(Registro log, String rotulo, String valor) {
        log.log(RECUO + pontilhado(rotulo, 20) + " " + valor);
    }

    // Lista de nomes quebrada em linhas de até ~LARGURA caracteres
    private static void listar(Registro log, List<String> itens) {
        String recuo = RECUO + "     ";
        if (itens.isEmpty()) {
            log.log(recuo + "nenhuma");
            return;
        }
        StringBuilder linha = new StringBuilder();
        for (int i = 0; i < itens.size(); i++) {
            String parte = itens.get(i) + (i < itens.size() - 1 ? "," : "");
            if (linha.length() > 0 && linha.length() + 1 + parte.length() > LARGURA - recuo.length()) {
                log.log(recuo + linha);
                linha.setLength(0);
            }
            if (linha.length() > 0) linha.append(' ');
            linha.append(parte);
        }
        log.log(recuo + linha);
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

    private static List<String> descrever(Map<Integer, Entrada> urna) {
        List<String> partes = new ArrayList<>();
        for (Entrada e : urna.values()) {
            partes.add(e.animal.getNomePopular() + " (" + formatar(e.tickets) + ")");
        }
        return partes;
    }

    // "Capivara ×3 · Quero-quero ×2", na ordem em que cada espécie apareceu
    private static String contarPorEspecie(List<Animal> sorteados) {
        if (sorteados.isEmpty()) return "nenhum animal";
        Map<String, Integer> contagem = new LinkedHashMap<>();
        for (Animal a : sorteados) {
            Integer n = contagem.get(a.getNomePopular());
            contagem.put(a.getNomePopular(), n == null ? 1 : n + 1);
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : contagem.entrySet()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(e.getKey()).append(" ×").append(e.getValue());
        }
        return sb.toString() + "  (" + contagem.size() + " espécie(s) diferente(s))";
    }

    // Tickets podem ser fracionários com o boost (ex.: 2,5): mostra "2" ou "2,5", nunca "2,50000001"
    private static String formatar(double n) {
        double arredondado = Math.round(n * 100) / 100.0;
        if (arredondado == Math.rint(arredondado)) return String.valueOf((long) arredondado);
        return String.valueOf(arredondado).replace('.', ',');
    }

    private static String decimal(double n, int casas) {
        return String.format(PT_BR, "%." + casas + "f", n);
    }

    private static String pontilhado(String rotulo, int largura) {
        StringBuilder sb = new StringBuilder(rotulo).append(' ');
        while (sb.length() < largura) sb.append('.');
        return sb.toString();
    }

    private static String cortar(String texto, int largura) {
        return texto.length() <= largura ? texto : texto.substring(0, largura - 1) + "…";
    }

    private static String repetir(char c, int vezes) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < vezes; i++) sb.append(c);
        return sb.toString();
    }

    private static String centralizar(String texto, int largura) {
        return centralizar(texto, largura, ' ');
    }

    private static String centralizar(String texto, int largura, char preenchimento) {
        if (texto.length() >= largura) return texto;
        int esquerda = (largura - texto.length()) / 2;
        return repetir(preenchimento, esquerda) + texto + repetir(preenchimento, largura - texto.length() - esquerda);
    }
}
