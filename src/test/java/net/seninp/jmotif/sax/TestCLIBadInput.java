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

  /** Exit code (null if killed after the timeout) and stderr of one run. */
  private static final class Run {
    final Integer exitCode;
    final String stderr;

    Run(Integer exitCode, String stderr) {
      this.exitCode = exitCode;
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
    File err = dir.resolve("stderr").toFile();
    Process p = new ProcessBuilder(cmd).redirectOutput(dir.resolve("stdout").toFile())
        .redirectError(err).start();
    Integer code = null;
    if (p.waitFor(60, TimeUnit.SECONDS)) {
      code = p.exitValue();
    }
    else {
      p.destroyForcibly().waitFor();
    }
    return new Run(code, Files.readString(err.toPath(), StandardCharsets.UTF_8));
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
    String[] data = { SERIES, SERIES, UCR };
    for (int i = 0; i < mains.length; i++) {
      for (String t : new String[] { "0", "-0.01", "NaN" }) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        Run run = run(dir, mains[i], "-d", data[i], "-o", out.getPath(), "--threshold", t);
        String what = mains[i].getSimpleName() + " --threshold " + t;
        assertUsageError(what, run,
            "normalization threshold must be > 0, got " + Double.parseDouble(t));
        // the threshold is checked before the data is read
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
