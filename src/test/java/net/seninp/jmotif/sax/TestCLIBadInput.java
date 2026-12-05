package net.seninp.jmotif.sax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import net.seninp.jmotif.sax.bitmap.TSBitmapPrinter;
import net.seninp.jmotif.sax.bitmap.UCRdataBitmapPrinter;

/**
 * The command-line tools, run in a child JVM: bad input gives one "Error:" line and the usage on
 * stderr and a non-zero exit, not a stack trace.
 */
public class TestCLIBadInput {

  private static final String SERIES = "src/resources/test-data/ecg0606_1.csv";
  private static final String UCR = "src/resources/dataset/CBF/CBF_TRAIN";

  /** Exit code (null if killed after the timeout), stdout and stderr of one run. */
  private static final class Run {
    final Integer exitCode;
    final String stdout;
    final String stderr;

    Run(Integer exitCode, String stdout, String stderr) {
      this.exitCode = exitCode;
      this.stdout = stdout;
      this.stderr = stderr;
    }
  }

  private static Run run(Path dir, Class<?> mainClass, String... args)
      throws IOException, InterruptedException {
    List<String> cmd = new ArrayList<String>();
    cmd.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
    cmd.addAll(Arrays.asList("-Xmx256m", "-cp", System.getProperty("java.class.path"),
        mainClass.getName()));
    cmd.addAll(Arrays.asList(args));
    File out = dir.resolve("stdout").toFile();
    File err = dir.resolve("stderr").toFile();
    ProcessBuilder pb = new ProcessBuilder(cmd).redirectOutput(out).redirectError(err);
    // the JVM prints "Picked up ..." on stderr when either is set, and stderr must start with Error:
    pb.environment().remove("JAVA_TOOL_OPTIONS");
    pb.environment().remove("JDK_JAVA_OPTIONS");
    Process p = pb.start();
    Integer code = null;
    if (p.waitFor(60, TimeUnit.SECONDS)) {
      code = p.exitValue();
    }
    else {
      p.destroyForcibly().waitFor();
    }
    return new Run(code, Files.readString(out.toPath(), StandardCharsets.UTF_8),
        Files.readString(err.toPath(), StandardCharsets.UTF_8));
  }

  private static void assertUsageError(String what, Run run, String message) {
    assertTrue(what + " did not stop within the timeout", run.exitCode != null);
    assertNotEquals(what + " exit code", 0, run.exitCode.intValue());
    assertTrue(what + " stderr:\n" + run.stderr, run.stderr.contains("Error: " + message));
    assertTrue(what + " usage:\n" + run.stderr,
        run.stderr.contains("Usage: <main class> [options]"));
    assertFalse(what + " printed a stack trace:\n" + run.stderr, run.stderr.contains("\tat "));
    assertFalse(what + " printed an exception:\n" + run.stderr, run.stderr.contains("Exception"));
  }

  @Test
  public void testBadThresholdIsAnErrorLine() throws Exception {
    Class<?>[] mains = { SAXCLIConverter.class, TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      for (String t : new String[] { "0", "-0.01", "NaN" }) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        // the data file does not exist: only a check made before reading the data gives the
        // threshold error; without it the missing file ends in a stack trace
        String missing = dir.resolve("no-such-file.txt").toString();
        Run run = run(dir, main, "-d", missing, "-o", out.getPath(), "--threshold", t);
        String what = main.getSimpleName() + " --threshold " + t;
        assertUsageError(what, run,
            "normalization threshold must be > 0, got " + Double.parseDouble(t));
        // exit -10: 246 on Linux and macOS, -10 on Windows
        assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
        assertTrue(what + ": first stderr line", run.stderr.startsWith("Error: "));
        assertFalse(what + " wrote output", out.exists());
      }
    }
  }

  @Test
  public void testOtherIllegalArgumentIsAnErrorLine() throws Exception {
    // PAA size 0 reaches the heat map, whose image constructor throws IllegalArgumentException
    Path dir = Files.createTempDirectory("jmotif-cli");
    Run run = run(dir, UCRdataBitmapPrinter.class, "-d", UCR, "-o",
        dir.resolve("out.txt").toString(), "-b", dir.resolve("chart.png").toString(), "-p", "0");
    assertUsageError("UCRdataBitmapPrinter -p 0", run, "");
    // a non-numeric value in UCR data throws NumberFormatException, an IllegalArgumentException
    Path bad = dir.resolve("bad_TRAIN");
    Files.writeString(bad, "1 0.5 abc 0.7\n");
    run = run(dir, UCRdataBitmapPrinter.class, "-d", bad.toString(), "-o",
        dir.resolve("out2.txt").toString());
    assertUsageError("UCRdataBitmapPrinter, non-numeric data", run, "");
  }

  @Test
  public void testUnknownOptionIsAnErrorLine() throws Exception {
    // each run would succeed without the bad argument; before, the tools ignored it and exited 0
    Class<?>[] mains = { SAXCLIConverter.class, TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    // -x: a single-dash unknown option is an option too, not a stray word
    String[][] bad = { { "--bogus", "5" }, { "-x" }, { "stray" }, { "--threshold=0.5" } };
    String[] message = { "unknown option: --bogus", "unknown option: -x",
        "unexpected argument: stray", "unknown option: --threshold=0.5" };
    for (Class<?> main : mains) {
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      for (int i = 0; i < bad.length; i++) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        File chart = dir.resolve("chart.png").toFile();
        List<String> args = new ArrayList<String>(Arrays.asList("-d", data, "-o", out.getPath()));
        if (SAXCLIConverter.class != main) {
          args.addAll(Arrays.asList("-b", chart.getPath()));
        }
        args.addAll(Arrays.asList(bad[i]));
        Run run = run(dir, main, args.toArray(new String[args.size()]));
        String what = main.getSimpleName() + " " + String.join(" ", bad[i]);
        assertUsageError(what, run, message[i]);
        assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
        assertTrue(what + ": first stderr line", run.stderr.startsWith("Error: " + message[i]));
        assertFalse(what + " wrote output", out.exists());
        assertFalse(what + " wrote a bitmap", chart.exists());
      }
    }
  }

  @Test
  public void testHelpPrintsTheUsage() throws Exception {
    Class<?>[] mains = { SAXCLIConverter.class, TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      for (String help : new String[] { "--help", "-h" }) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        Run run = run(dir, main, help);
        String what = main.getSimpleName() + " " + help;
        assertEquals(what + " exit code, stderr:\n" + run.stderr, Integer.valueOf(0), run.exitCode);
        assertTrue(what + " stdout:\n" + run.stdout,
            run.stdout.startsWith("Usage: <main class> [options]"));
        assertTrue(what + " lists --help:\n" + run.stdout, run.stdout.contains("--help, -h"));
        assertEquals(what + " stderr", "", run.stderr);
      }
    }
  }

  @Test
  public void testPaaSizeBelowOneIsAnErrorLine() throws Exception {
    // before, -p 0 wrote output from empty words (TSBitmapPrinter exit 0; UCRdataBitmapPrinter
    // failed in the heat map after writing it) and -p -1 threw NegativeArraySizeException
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      for (String p : new String[] { "0", "-1" }) {
        for (boolean dataExists : new boolean[] { true, false }) {
          Path dir = Files.createTempDirectory("jmotif-cli");
          File out = dir.resolve("out.txt").toFile();
          File chart = dir.resolve("chart.png").toFile();
          // with a data file that does not exist, only a check made before reading the data gives
          // the PAA error; without it the missing file ends in a different error
          String data = !dataExists ? dir.resolve("no-such-file.txt").toString()
              : UCRdataBitmapPrinter.class == main ? UCR : SERIES;
          Run run = run(dir, main, "-d", data, "-o", out.getPath(), "-b", chart.getPath(), "-p",
              p);
          String what = main.getSimpleName() + " -p " + p + (dataExists ? "" : ", no data file");
          assertUsageError(what, run, "PAA size must be > 0, got " + p);
          assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
          assertFalse(what + " wrote output", out.exists());
          assertFalse(what + " wrote a bitmap", chart.exists());
        }
      }
    }
  }

  @Test
  public void testGoodThresholdStillConverts() throws Exception {
    Path dir = Files.createTempDirectory("jmotif-cli");
    Path out = dir.resolve("out.txt");
    Run run = run(dir, SAXCLIConverter.class, "-d", SERIES, "-o", out.toString(), "--threshold",
        "0.01");
    assertEquals("exit code, stderr:\n" + run.stderr, Integer.valueOf(0), run.exitCode);
    assertTrue(Files.readAllLines(out).get(0).startsWith("0, "));
  }
}
