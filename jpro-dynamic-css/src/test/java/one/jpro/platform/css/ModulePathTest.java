package one.jpro.platform.css;

import modulepath.ModulePathApp;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModulePathTest {

    @Test
    void cssStringAddsStylesheetOnModulePath() throws Exception {
        Path log = Files.createTempFile("module-path-test", ".log");
        try {
            Process process = new ProcessBuilder(
                    Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "--module-path", System.getProperty("test.modulePath"),
                    "--add-modules", "one.jpro.platform.dynamic.css",
                    "-cp", new File(ModulePathApp.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath(),
                    "modulepath.ModulePathApp")
                    .redirectErrorStream(true).redirectOutput(log.toFile()).start();
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            process.destroyForcibly().waitFor();
            String output = Files.readString(log, StandardCharsets.UTF_8);
            assertTrue(finished, output);
            assertEquals(0, process.exitValue(), output);
        } finally {
            Files.deleteIfExists(log);
        }
    }
}
