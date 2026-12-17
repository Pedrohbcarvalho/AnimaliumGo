package labd2m.ufv.animaliumgo.Controller;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import labd2m.ufv.animaliumgo.R;
import labd2m.ufv.animaliumgo.Util.MyApp;
import labd2m.ufv.animaliumgo.View.AdapterTroca;

// Primeira tela da troca: encontra o aparelho do outro jogador e abre a conexão Bluetooth.
// Os dois celulares ficam ouvindo (AcceptThread); quem toca no nome do outro conecta
// (ConnectThread). Conectados, os dois abrem a TrocaListaAnimaisActivity (troca de espécies).
public class TrocaListaUsuariosActivity extends Activity implements AdapterView.OnItemClickListener {

    private static final String TAG = "TROCA";
    private static final int REQUEST_VISIVEL = 1;
    private static final int REQUEST_LOCALIZACAO = 2;
    private static final int REQUEST_BLUETOOTH = 3;
    // Tempo em que o aparelho fica visível para os outros jogadores
    private static final int SEGUNDOS_VISIVEL = 300;

    protected static final String NAME = "SERVIDOR_TROCAS";
    protected static final UUID uuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private final BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
    private final List<BluetoothDevice> bluetoothDevices = new ArrayList<>();
    private AdapterTroca adapterTroca;

    private AcceptThread acceptThread;
    private ConnectThread connectThread;
    private boolean receptorRegistrado = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_troca_lista_usuarios);

        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Este aparelho não tem Bluetooth.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        ListView listView = (ListView) findViewById(R.id.bluetooth_user_list);
        adapterTroca = new AdapterTroca(bluetoothDevices, this);
        listView.setAdapter(adapterTroca);
        listView.setOnItemClickListener(this);

        // Registrado UMA vez (antes era registrado de novo a cada busca e a lista duplicava)
        IntentFilter filtro = new IntentFilter();
        filtro.addAction(BluetoothDevice.ACTION_FOUND);
        filtro.addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED);
        filtro.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        // EXPORTED: os avisos da busca Bluetooth vêm do sistema, não do próprio app
        ContextCompat.registerReceiver(this, receiver, filtro, ContextCompat.RECEIVER_EXPORTED);
        receptorRegistrado = true;

        // Android 12+: o Bluetooth tem permissões próprias, pedidas antes de qualquer uso
        if (temPermissoesBluetooth()) {
            pedirVisibilidade();
        } else {
            ActivityCompat.requestPermissions(this, permissoesBluetooth(), REQUEST_BLUETOOTH);
        }
    }

    // Pede para o aparelho ficar visível: liga o Bluetooth se preciso e permite que o outro
    // jogador encontre este celular na busca
    private void pedirVisibilidade() {
        Intent visivel = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
        visivel.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, SEGUNDOS_VISIVEL);
        startActivityForResult(visivel, REQUEST_VISIVEL);
    }

    // No Android 11 ou anterior não há permissão de Bluetooth em tempo de execução
    private static String[] permissoesBluetooth() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return new String[0];
        return new String[]{Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE};
    }

    private boolean temPermissoesBluetooth() {
        for (String p : permissoesBluetooth()) {
            if (ActivityCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_VISIVEL) return;

        if (resultCode == RESULT_CANCELED || !bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "A troca precisa do Bluetooth ligado e do aparelho visível.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        iniciarServidor();
        listarPareados();
    }

    private void iniciarServidor() {
        if (acceptThread != null) return;
        acceptThread = new AcceptThread();
        acceptThread.start();
    }

    // Aparelhos já pareados aparecem logo, sem esperar a busca
    private void listarPareados() {
        for (BluetoothDevice d : bluetoothAdapter.getBondedDevices()) adicionar(d);
        adapterTroca.notifyDataSetChanged();
    }

    private void adicionar(BluetoothDevice device) {
        if (device == null || device.getName() == null) return;
        for (BluetoothDevice d : bluetoothDevices) {
            if (d.getAddress().equals(device.getAddress())) return;
        }
        bluetoothDevices.add(device);
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            Button btn = (Button) findViewById(R.id.buscar);

            if (BluetoothDevice.ACTION_FOUND.equals(action)) {
                adicionar((BluetoothDevice) intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE));
                adapterTroca.notifyDataSetChanged();
            } else if (BluetoothAdapter.ACTION_DISCOVERY_STARTED.equals(action)) {
                Toast.makeText(context, "Procurando jogadores próximos...", Toast.LENGTH_LONG).show();
            } else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action)) {
                btn.setEnabled(true);
                btn.setTextColor(Color.parseColor("#000000"));
                if (bluetoothDevices.isEmpty()) {
                    Toast.makeText(context, "Nenhum jogador encontrado. O outro celular também precisa estar nesta tela.",
                            Toast.LENGTH_LONG).show();
                }
            }
        }
    };

    public void updateBT(View v) {
        // Android 6 a 11: a busca por aparelhos exige a permissão de localização.
        // No 12+ a BLUETOOTH_SCAN (neverForLocation) já basta.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCALIZACAO);
            return;
        }
        if (!bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "Ligue o Bluetooth para buscar jogadores.", Toast.LENGTH_LONG).show();
            return;
        }

        Button btn = (Button) findViewById(R.id.buscar);
        btn.setTextColor(Color.parseColor("#808080"));
        btn.setEnabled(false);

        bluetoothDevices.clear();
        listarPareados();
        if (bluetoothAdapter.isDiscovering()) bluetoothAdapter.cancelDiscovery();
        bluetoothAdapter.startDiscovery();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BLUETOOTH) {
            if (temPermissoesBluetooth()) {
                pedirVisibilidade();
            } else {
                Toast.makeText(this, "A troca precisa da permissão de dispositivos próximos (Bluetooth).",
                        Toast.LENGTH_LONG).show();
                finish();
            }
            return;
        }
        if (requestCode != REQUEST_LOCALIZACAO) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            updateBT(null);
        } else {
            Toast.makeText(this, "Sem a permissão de localização o Android não deixa buscar aparelhos.",
                    Toast.LENGTH_LONG).show();
        }
    }

    public void clickVoltar(View v) {
        finish();
    }

    @Override
    protected void onDestroy() {
        if (receptorRegistrado) unregisterReceiver(receiver);
        // Sem a permissão (Android 12+ e o jogador negou), mexer na busca lançaria SecurityException
        if (bluetoothAdapter != null && temPermissoesBluetooth() && bluetoothAdapter.isDiscovering()) {
            bluetoothAdapter.cancelDiscovery();
        }
        if (acceptThread != null) acceptThread.cancel();
        super.onDestroy();
    }

    @Override
    public void onItemClick(AdapterView<?> adapterView, View view, int idx, long id) {
        BluetoothDevice device = bluetoothDevices.get(idx);

        if (connectThread != null) connectThread.cancel();

        Toast.makeText(this, "Conectando a " + device.getName() + "...", Toast.LENGTH_SHORT).show();
        connectThread = new ConnectThread(device);
        connectThread.start();
    }

    private class AcceptThread extends Thread {
        private final BluetoothServerSocket mmServerSocket;

        AcceptThread() {
            BluetoothServerSocket tmp = null;
            try {
                tmp = bluetoothAdapter.listenUsingRfcommWithServiceRecord(NAME, uuid);
            } catch (IOException e) {
                Log.e(TAG, "Não foi possível abrir o servidor Bluetooth", e);
            }
            mmServerSocket = tmp;
        }

        public void run() {
            if (mmServerSocket == null) return; // Bluetooth desligado: nada a ouvir
            try {
                BluetoothSocket socket = mmServerSocket.accept();
                if (socket != null) {
                    manageMyConnectedSocket(socket);
                    mmServerSocket.close();
                }
            } catch (IOException e) {
                Log.d(TAG, "Servidor Bluetooth encerrado: " + e.getMessage());
            }
        }

        void cancel() {
            try {
                if (mmServerSocket != null) mmServerSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "Erro ao fechar o servidor Bluetooth", e);
            }
        }
    }

    private class ConnectThread extends Thread {
        private final BluetoothSocket mmSocket;

        ConnectThread(BluetoothDevice device) {
            BluetoothSocket tmp = null;
            try {
                tmp = device.createRfcommSocketToServiceRecord(uuid);
            } catch (IOException e) {
                Log.e(TAG, "Não foi possível criar o socket", e);
            }
            mmSocket = tmp;
        }

        public void run() {
            if (mmSocket == null) return;
            // A busca deixa a conexão lenta
            bluetoothAdapter.cancelDiscovery();
            try {
                mmSocket.connect();
            } catch (IOException connectException) {
                cancel();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(TrocaListaUsuariosActivity.this,
                                "Não foi possível conectar. O outro jogador precisa estar nesta tela.",
                                Toast.LENGTH_LONG).show();
                    }
                });
                return;
            }
            manageMyConnectedSocket(mmSocket);
        }

        void cancel() {
            try {
                if (mmSocket != null) mmSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "Erro ao fechar o socket", e);
            }
        }
    }

    private void manageMyConnectedSocket(BluetoothSocket socket) {
        Log.d(TAG, "Conexão Bluetooth estabelecida");
        if (acceptThread != null) acceptThread.cancel();

        MyApp.setBluetoothSocket(socket);
        startActivity(new Intent(this, TrocaListaAnimaisActivity.class));
        finish();
    }
}
