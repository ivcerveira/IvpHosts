package br.com.ivp;

import java.io.BufferedWriter;
import java.io.IOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PingUtils {
    private static final Logger LOGGER =
            Logger.getLogger(PingUtils.class.getName());

    private static final String PING_N = "@ping -n 8 ";
    private static final String PING_T = "@ping -t ";

    private record PingTarget(String hostName, String safeHostName, String ipAddress) {}

    public static void runPing(List<Host> selectedHosts, boolean continuous) {
        Objects.requireNonNull(selectedHosts, "selectedHosts");

        if (selectedHosts.isEmpty()) {
            throw new IllegalArgumentException(
                    "Selecione um ou mais hosts para executar o Ping.");
        }

        // Valida todos primeiro para não iniciar apenas parte dos pings
        // caso algum host selecionado tenha um IP inválido.
        List<PingTarget> targets = new ArrayList<>();

        for (Host host : selectedHosts) {
            Objects.requireNonNull(host, "host");

            String hostName = host.hostname() == null ? "" : host.hostname();
            String displayName = hostName.isBlank() ? "Host" : hostName;
            String safeHostName = displayName.replaceAll("[^A-Za-z0-9._-]", "_");

            String ipAddress;
            try {
                ipAddress = validateIpAddress(host.ipAddress());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(
                        "Host " + displayName + ": " + ex.getMessage(), ex);
            }

            targets.add(new PingTarget(displayName, safeHostName, ipAddress));
        }

        // Cada host selecionado abre sua própria janela de ping.
        for (PingTarget target : targets) {
            String pingCommand =
                    (continuous ? PING_T : PING_N) + target.ipAddress();

            try {
                Path batchFile = createBatchFile(
                        target.safeHostName(),
                        target.ipAddress(),
                        UUID.randomUUID().toString(),
                        pingCommand
                );
                executeBatchFile(batchFile);
            } catch (IOException ex) {
                LOGGER.log(
                        Level.SEVERE,
                        "Erro ao iniciar o ping para " + target.hostName(),
                        ex
                );
            }
        }
    }

    private static String validateIpAddress(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            throw new IllegalArgumentException(
                    "o host selecionado não possui um endereço IP.");
        }

        if (ipAddress.contains(":")) {
            if (!ipAddress.matches("[0-9A-Fa-f:.]+")) {
                throw new IllegalArgumentException(
                        "o endereço IP selecionado é inválido.");
            }

            try {
                if (InetAddress.getByName(ipAddress) instanceof Inet6Address) {
                    return ipAddress;
                }
            } catch (UnknownHostException ex) {
                throw new IllegalArgumentException(
                        "o endereço IP selecionado é inválido.", ex);
            }

            throw new IllegalArgumentException(
                    "o endereço IP selecionado é inválido.");
        }

        String[] octets = ipAddress.split("\\.", -1);

        if (octets.length != 4) {
            throw new IllegalArgumentException(
                    "o endereço IP selecionado é inválido.");
        }

        for (String octet : octets) {
            if (!octet.matches("\\d{1,3}")
                    || Integer.parseInt(octet) > 255) {
                throw new IllegalArgumentException(
                        "o endereço IP selecionado é inválido.");
            }
        }

        return ipAddress;
    }

    private static Path createBatchFile(
            String hostName,
            String ipAddress,
            String fileSuffix,
            String pingCommand
    ) throws IOException {
        String tempDir = System.getProperty("java.io.tmpdir");

        if (tempDir == null || tempDir.isBlank()) {
            throw new IOException("Diretório temporário não encontrado.");
        }

        Path batchFile = Path.of(
                tempDir,
                "ping_test_" + fileSuffix + ".bat"
        );

        try (BufferedWriter writer =
                     Files.newBufferedWriter(batchFile, Charset.defaultCharset())) {
            writer.write("@echo off");
            writer.newLine();
            writer.write("@cls");
            writer.newLine();
            writer.write("@title Ping " + hostName + " [" + ipAddress + "]");
            writer.newLine();
            writer.write(pingCommand);
            writer.newLine();
            writer.write("@pause");
            writer.newLine();
        }

        return batchFile;
    }

    private static void executeBatchFile(Path batchFile) throws IOException {
        new ProcessBuilder(
                "rundll32",
                "SHELL32.DLL,ShellExec_RunDLL",
                batchFile.toString()
        ).start();
    }
}
