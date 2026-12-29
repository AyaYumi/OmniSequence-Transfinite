package com.atir.molecularmanipulator;

import static org.junit.jupiter.api.Assertions.assertEquals;

public final class WithoutEcoProbe {
    private WithoutEcoProbe() {}

    public static void run(Class<?> main) throws Exception {
        // FML guards mod classes against loading outside its own loader. Check the real
        // ECO-free classpath in a separate JVM, omitting the test-only API bundle too.
        var classpath = java.util.Arrays.stream(System.getProperty("java.class.path").split(java.io.File.pathSeparator))
                .filter(value -> !value.contains("neoecoae-") && !value.endsWith("test-contracts.jar"))
                .distinct().collect(java.util.stream.Collectors.joining(java.io.File.pathSeparator));
        var probe = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(),
                "-cp", classpath, main.getName()).redirectErrorStream(true).start();
        var output = new String(probe.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(0, probe.waitFor(), output);
    }
}
