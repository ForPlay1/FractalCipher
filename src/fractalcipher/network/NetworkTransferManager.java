package fractalcipher.network;

import fractalcipher.utils.AppLogger;
import fractalcipher.domain.EncryptionMode;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class NetworkTransferManager {

    public static final int DEFAULT_PORT = 8888;
    public static final int DISCOVERY_PORT = 8889;

    private static final String DISCOVER_MSG = "FRACTAL_CIPHER_DISCOVER";
    private static final String RESPONSE_MSG = "FRACTAL_CIPHER_HERE";
    private static final int CONNECT_TIMEOUT_MS = 5000;

    private static final AtomicBoolean DISCOVERY_STARTED = new AtomicBoolean(false);
    private static volatile DatagramSocket discoverySocket;

    public record NetworkPacket(
            String permutationName,
            String diffusionName,
            String originalFileName,
            byte[] encryptedImageBytes,
            EncryptionMode encryptionMode
    ) implements Serializable {
        @Serial
        private static final long serialVersionUID = 2L;
    }

    public static void startDiscoveryListener() {
        if (!DISCOVERY_STARTED.compareAndSet(false, true)) {
            AppLogger.info("UDP discovery listener уже запущен");
            return;
        }

        Thread listener = new Thread(() -> {
            try (DatagramSocket socket = new DatagramSocket(null)) {
                socket.setReuseAddress(true);
                socket.setBroadcast(true);
                socket.bind(new InetSocketAddress(DISCOVERY_PORT));
                discoverySocket = socket;
                AppLogger.info("UDP discovery listener слушает порт " + DISCOVERY_PORT);

                byte[] buf = new byte[256];
                byte[] respBytes = RESPONSE_MSG.getBytes(StandardCharsets.UTF_8);

                while (!Thread.currentThread().isInterrupted()) {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    socket.receive(packet);
                    String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);

                    if (DISCOVER_MSG.equals(msg)) {
                        AppLogger.info("Discovery probe от " + packet.getAddress().getHostAddress()
                                + ":" + packet.getPort());
                        DatagramPacket response = new DatagramPacket(
                                respBytes, respBytes.length, packet.getAddress(), packet.getPort());
                        socket.send(response);
                    }
                }
            } catch (Throwable e) {
                AppLogger.error("UDP discovery listener остановлен на порту " + DISCOVERY_PORT, e);
            } finally {
                DISCOVERY_STARTED.set(false);
                discoverySocket = null;
            }
        }, "udp-discovery-listener");
        listener.setDaemon(true);
        listener.start();
    }

    public static void stopDiscoveryListener() {
        DatagramSocket s = discoverySocket;
        if (s != null) {
            try {
                s.close();
            } catch (Exception ignored) {}
        }
        DISCOVERY_STARTED.set(false);
    }

    public static List<String> discoverReceivers(int timeoutMs) {
        Set<String> ips = new LinkedHashSet<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            byte[] reqBytes = DISCOVER_MSG.getBytes(StandardCharsets.UTF_8);

            Set<String> targets = new LinkedHashSet<>();
            targets.add("255.255.255.255");
            targets.add("127.0.0.1");
            try {
                var ifaces = NetworkInterface.getNetworkInterfaces();
                while (ifaces.hasMoreElements()) {
                    NetworkInterface ni = ifaces.nextElement();
                    if (!ni.isUp() || ni.isLoopback()) continue;
                    for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                        InetAddress b = ia.getBroadcast();
                        if (b != null) targets.add(b.getHostAddress());
                    }
                }
            } catch (SocketException e) {
                AppLogger.warning("Не удалось перечислить сетевые интерфейсы: " + e.getMessage());
            }

            AppLogger.info("Discovery probes -> " + targets);
            for (String t : targets) {
                sendProbe(socket, reqBytes, t);
            }

            socket.setSoTimeout(200);
            long deadline = System.currentTimeMillis() + timeoutMs;

            while (System.currentTimeMillis() < deadline) {
                byte[] rbuf = new byte[256];
                DatagramPacket rpacket = new DatagramPacket(rbuf, rbuf.length);
                try {
                    socket.receive(rpacket);
                    String msg = new String(rpacket.getData(), 0, rpacket.getLength(), StandardCharsets.UTF_8);
                    if (RESPONSE_MSG.equals(msg)) {
                        String ip = rpacket.getAddress().getHostAddress();
                        ips.add(ip);
                        AppLogger.info("Discovery response от " + ip);
                    }
                } catch (SocketTimeoutException ignored) {
                }
            }
            AppLogger.info("Discovery завершён, найдено: " + ips);
        } catch (Throwable e) {
            AppLogger.error("Ошибка поиска устройств", e);
        }
        return new ArrayList<>(ips);
    }

    private static void sendProbe(DatagramSocket socket, byte[] data, String host) {
        try {
            InetAddress addr = InetAddress.getByName(host);
            socket.send(new DatagramPacket(data, data.length, addr, DISCOVERY_PORT));
        } catch (IOException ignored) {
        }
    }

    public static class SenderSession implements AutoCloseable {
        private final Socket socket;
        private final ObjectOutputStream out;
        private final byte[] masterKey;

        private SenderSession(Socket socket, ObjectOutputStream out, byte[] masterKey) {
            this.socket = socket;
            this.out = out;
            this.masterKey = masterKey;
        }

        public byte[] getMasterKey() {
            return masterKey;
        }

        public void sendPacket(NetworkPacket packet) throws IOException {
            out.writeObject(packet);
            out.flush();
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    public static SenderSession connectAsSender(String targetIp, int port, EcdhKeyExchange ecdh) throws Exception {
        Socket socket = new Socket();
        try {
            AppLogger.info("Подключение к " + targetIp + ":" + port);
            socket.connect(new InetSocketAddress(targetIp, port), CONNECT_TIMEOUT_MS);
            socket.setTcpNoDelay(true);

            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            out.writeObject(ecdh.getPublicKey());
            out.flush();

            byte[] receiverKey = (byte[]) in.readObject();
            byte[] masterKey = ecdh.generateSharedSecret(receiverKey);
            AppLogger.info("ECDH на отправителе завершён");
            return new SenderSession(socket, out, masterKey);
        } catch (Throwable e) {
            AppLogger.error("Не удалось подключиться к " + targetIp + ":" + port
                    + ". Проверьте брандмауэр Windows и что приёмник запущен", e);
            closeQuietly(socket);
            throw e;
        }
    }

    public static class ReceiverSession implements AutoCloseable {
        private final ServerSocket serverSocket;
        private final Socket socket;
        private final ObjectInputStream in;
        private final byte[] masterKey;

        private ReceiverSession(ServerSocket serverSocket, Socket socket, ObjectInputStream in, byte[] masterKey) {
            this.serverSocket = serverSocket;
            this.socket = socket;
            this.in = in;
            this.masterKey = masterKey;
        }

        public byte[] getMasterKey() {
            return masterKey;
        }

        public NetworkPacket receivePacket() throws Exception {
            return (NetworkPacket) in.readObject();
        }

        @Override
        public void close() throws IOException {
            stopDiscoveryListener();
            closeQuietly(socket);
            closeQuietly(serverSocket);
        }
    }

    public static ReceiverSession openAsReceiver(int port, EcdhKeyExchange ecdh) throws Exception {
        ServerSocket serverSocket = new ServerSocket();
        try {
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(port));
            AppLogger.info("Ожидание подключения на TCP порту " + port);

            Socket socket = serverSocket.accept();
            socket.setTcpNoDelay(true);
            AppLogger.info("Подключился отправитель: " + socket.getRemoteSocketAddress());

            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            byte[] senderKey = (byte[]) in.readObject();
            out.writeObject(ecdh.getPublicKey());
            out.flush();

            byte[] masterKey = ecdh.generateSharedSecret(senderKey);
            AppLogger.info("ECDH на приёмнике завершён");
            return new ReceiverSession(serverSocket, socket, in, masterKey);
        } catch (Throwable e) {
            AppLogger.error("Ошибка приёмника на порту " + port
                    + ". Проверьте брандмауэр Windows (разрешите FractalCipher.exe, TCP " + port + ")", e);
            closeQuietly(serverSocket);
            throw e;
        }
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException ignored) {
            }
        }
    }
}

