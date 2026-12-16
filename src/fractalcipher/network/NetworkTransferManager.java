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

public class NetworkTransferManager {

    public static final int DEFAULT_PORT = 8888;
    public static final int DISCOVERY_PORT = 8889;

    private static final String DISCOVER_MSG = "FRACTAL_CIPHER_DISCOVER";
    private static final String RESPONSE_MSG = "FRACTAL_CIPHER_HERE";
    private static final int CONNECT_TIMEOUT_MS = 5000;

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
        Thread listener = new Thread(() -> {
            try (DatagramSocket socket = new DatagramSocket(DISCOVERY_PORT)) {
                socket.setBroadcast(true);
                byte[] buf = new byte[256];
                byte[] respBytes = RESPONSE_MSG.getBytes(StandardCharsets.UTF_8);

                while (!Thread.currentThread().isInterrupted()) {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    socket.receive(packet);
                    String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);

                    if (DISCOVER_MSG.equals(msg)) {
                        DatagramPacket response = new DatagramPacket(
                                respBytes, respBytes.length, packet.getAddress(), packet.getPort());
                        socket.send(response);
                    }
                }
            } catch (IOException e) {
                AppLogger.warning("UDP listener остановлен: " + e.getMessage());
            }
        }, "udp-discovery-listener");
        listener.setDaemon(true);
        listener.start();
    }

    public static List<String> discoverReceivers(int timeoutMs) {
        Set<String> ips = new LinkedHashSet<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            byte[] reqBytes = DISCOVER_MSG.getBytes(StandardCharsets.UTF_8);

            sendProbe(socket, reqBytes, "255.255.255.255");
            sendProbe(socket, reqBytes, "127.0.0.1");

            socket.setSoTimeout(timeoutMs);
            long deadline = System.currentTimeMillis() + timeoutMs;

            while (System.currentTimeMillis() < deadline) {
                byte[] rbuf = new byte[256];
                DatagramPacket rpacket = new DatagramPacket(rbuf, rbuf.length);
                try {
                    socket.receive(rpacket);
                    String msg = new String(rpacket.getData(), 0, rpacket.getLength(), StandardCharsets.UTF_8);
                    if (RESPONSE_MSG.equals(msg)) {
                        ips.add(rpacket.getAddress().getHostAddress());
                    }
                } catch (SocketTimeoutException e) {
                    break;
                }
            }
        } catch (IOException e) {
            AppLogger.warning("Ошибка поиска устройств: " + e.getMessage());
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
            socket.connect(new InetSocketAddress(targetIp, port), CONNECT_TIMEOUT_MS);
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            out.writeObject(ecdh.getPublicKey());
            out.flush();

            byte[] receiverKey = (byte[]) in.readObject();
            byte[] masterKey = ecdh.generateSharedSecret(receiverKey);

            return new SenderSession(socket, out, masterKey);
        } catch (Exception e) {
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
            closeQuietly(socket);
            closeQuietly(serverSocket);
        }
    }

    public static ReceiverSession openAsReceiver(int port, EcdhKeyExchange ecdh) throws Exception {
        ServerSocket serverSocket = new ServerSocket(port);
        Socket socket = null;
        try {
            socket = serverSocket.accept();
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            byte[] senderKey = (byte[]) in.readObject();

            out.writeObject(ecdh.getPublicKey());
            out.flush();

            byte[] masterKey = ecdh.generateSharedSecret(senderKey);

            return new ReceiverSession(serverSocket, socket, in, masterKey);
        } catch (Exception e) {
            closeQuietly(socket);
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

