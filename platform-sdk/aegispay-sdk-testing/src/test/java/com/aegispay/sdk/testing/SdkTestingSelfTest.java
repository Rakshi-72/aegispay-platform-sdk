package com.aegispay.sdk.testing;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SdkTestingSelfTest {

    @Test
    void archRulesPassOnCoreAndDetectSimulatedViolations() {
        var coreClasses = new ClassFileImporter().importPackages("com.aegispay.sdk.core");
        AegisArchRules.domainMustBeFrameworkFree("com.aegispay.sdk.core..").check(coreClasses);
        AegisArchRules.noStdoutOrStderrLogging().check(coreClasses);
        AegisArchRules.noThreadLocalIn("com.aegispay.sdk.core..").check(coreClasses);

        var badClasses = new ClassFileImporter().importClasses(SimulatedViolations.class);
        assertThrows(AssertionError.class, () ->
                AegisArchRules.noThreadLocalIn("com.aegispay.sdk.testing..").check(badClasses));
        assertThrows(AssertionError.class, () ->
                AegisArchRules.noStdoutOrStderrLogging().check(badClasses));
    }

    @Test
    void generatesEphemeralPkcs12MtlsBundle(@TempDir Path tempDir) throws Exception {
        var bundle = TestMtlsCerts.generate(tempDir, "changeit");
        assertTrue(Files.exists(bundle.serverKeystore()));
        assertTrue(Files.exists(bundle.serverTruststore()));
        assertTrue(Files.exists(bundle.clientKeystore()));
    }

    static final class SimulatedViolations {
        @SuppressWarnings("unused")
        private static final ThreadLocal<String> FORBIDDEN_TL = new ThreadLocal<>();

        void badPrint() {
            System.out.println("forbidden");
        }
    }
}
