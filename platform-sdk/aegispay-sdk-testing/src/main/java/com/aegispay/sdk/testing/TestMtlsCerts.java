package com.aegispay.sdk.testing;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Generates ephemeral self-signed PKCS12 keystores/truststores via JDK {@code keytool} for mTLS tests.
 */
public final class TestMtlsCerts {

    public record CertBundle(Path serverKeystore, Path serverTruststore, Path clientKeystore, String password) {}

    private TestMtlsCerts() {}

    public static CertBundle generate(Path certDirectory, String password) throws IOException, InterruptedException {
        Path keytool = Path.of(System.getProperty("java.home"), "bin", isWindows() ? "keytool.exe" : "keytool");
        Path serverKeyStore = certDirectory.resolve("server.p12");
        Path clientKeyStore = certDirectory.resolve("client.p12");
        Path serverCert = certDirectory.resolve("server.cer");
        Path clientCert = certDirectory.resolve("client.cer");
        Path truststore = certDirectory.resolve("truststore.p12");

        run(keytool, "-genkeypair", "-alias", "server", "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost,ip:127.0.0.1",
                "-keystore", serverKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", password, "-keypass", password, "-validity", "2");
        run(keytool, "-genkeypair", "-alias", "client", "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=aegispay-client",
                "-keystore", clientKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", password, "-keypass", password, "-validity", "2");
        run(keytool, "-exportcert", "-alias", "server", "-keystore", serverKeyStore.toString(),
                "-storepass", password, "-file", serverCert.toString(), "-rfc");
        run(keytool, "-exportcert", "-alias", "client", "-keystore", clientKeyStore.toString(),
                "-storepass", password, "-file", clientCert.toString(), "-rfc");
        run(keytool, "-importcert", "-noprompt", "-alias", "server", "-file", serverCert.toString(),
                "-keystore", truststore.toString(), "-storetype", "PKCS12", "-storepass", password);
        run(keytool, "-importcert", "-noprompt", "-alias", "client", "-file", clientCert.toString(),
                "-keystore", truststore.toString(), "-storetype", "PKCS12", "-storepass", password);

        return new CertBundle(serverKeyStore, truststore, clientKeyStore, password);
    }

    private static void run(Path keytool, String... args) throws IOException, InterruptedException {
        List<String> keytoolCommand = new java.util.ArrayList<>(args.length + 1);
        keytoolCommand.add(keytool.toString());
        keytoolCommand.addAll(List.of(args));
        Process process = new ProcessBuilder(keytoolCommand).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes());
        if (process.waitFor() != 0) {
            throw new IllegalStateException("keytool failed: " + output);
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }
}
