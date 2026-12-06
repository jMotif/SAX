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
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Assume;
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

  /** A file the run cannot use (ruling of 2026-12-06): exit 246 and stderr is one Error: line. */
  private static void assertFileError(String what, Run run, String message) {
    assertTrue(what + " did not stop within the timeout", run.exitCode != null);
    assertEquals(what + " exit code, stderr:\n" + run.stderr, 246, run.exitCode.intValue() & 0xFF);
    assertEquals(what + " stderr", "Error: " + message + System.lineSeparator(), run.stderr);
  }

  /** The arguments for a run of {@code main} on {@code data} with output {@code out}. */
  private static String[] fileArgs(Class<?> main, String data, String out, String chart) {
    List<String> args = new ArrayList<String>(Arrays.asList("-d", data, "-o", out));
    if (SAXCLIConverter.class != main) {
      args.addAll(Arrays.asList("-b", chart));
    }
    return args.toArray(new String[args.size()]);
  }

  private static final Class<?>[] ALL_MAINS = { SAXCLIConverter.class, TSBitmapPrinter.class,
      UCRdataBitmapPrinter.class };

  @Test
  public void testMissingInputIsAnErrorLine() throws Exception {
    // before, the converter printed "error occured while parsing parameters" and a stack trace
    // (exit 255) and the printers a stack trace (exit 1)
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      File chart = dir.resolve("chart.png").toFile();
      String missing = dir.resolve("no-such-file.txt").toString();
      Run run = run(dir, main, fileArgs(main, missing, out.getPath(), chart.getPath()));
      String what = main.getSimpleName() + " with a missing input";
      assertFileError(what, run, "cannot read input file " + missing + ": no such file");
      assertFalse(what + " wrote output", out.exists());
      assertFalse(what + " wrote a bitmap", chart.exists());

      run = run(dir, main, fileArgs(main, dir.toString(), out.getPath(), chart.getPath()));
      what = main.getSimpleName() + " with a directory as input";
      assertFileError(what, run, "cannot read input file " + dir + ": it is a directory");
      assertFalse(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testUnreadableInputIsAnErrorLine() throws Exception {
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      Path data = dir.resolve("data.txt");
      Files.copy(Path.of(UCRdataBitmapPrinter.class == main ? UCR : SERIES), data);
      Assume.assumeTrue("POSIX permissions", Files.getFileStore(data).supportsFileAttributeView(
          "posix"));
      Files.setPosixFilePermissions(data, PosixFilePermissions.fromString("-w-------"));
      // root reads it anyway
      Assume.assumeFalse("the file is still readable", Files.isReadable(data));
      Run run = run(dir, main, fileArgs(main, data.toString(), out.getPath(),
          dir.resolve("chart.png").toString()));
      String what = main.getSimpleName() + " with an unreadable input";
      assertFileError(what, run, "cannot read input file " + data + ": permission denied");
      assertFalse(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testUnwritableOutputIsAnErrorLine() throws Exception {
    // before, the converter printed a stack trace after the conversion (exit 255), the printers
    // a stack trace (exit 1)
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      File chart = dir.resolve("chart.png").toFile();
      Path noDir = dir.resolve("no-such-dir");
      String out = noDir.resolve("out.txt").toString();
      Run run = run(dir, main, fileArgs(main, data, out, chart.getPath()));
      String what = main.getSimpleName() + " -o in a missing directory";
      assertFileError(what, run, "cannot write output file " + out + ": no such directory "
          + noDir);
      assertFalse(what + " wrote a bitmap", chart.exists());

      run = run(dir, main, fileArgs(main, data, dir.toString(), chart.getPath()));
      what = main.getSimpleName() + " -o a directory";
      assertFileError(what, run, "cannot write output file " + dir + ": it is a directory");
      assertFalse(what + " wrote a bitmap", chart.exists());

      Path plain = Files.writeString(dir.resolve("plain.txt"), "x");
      out = plain.resolve("out.txt").toString();
      run = run(dir, main, fileArgs(main, data, out, chart.getPath()));
      what = main.getSimpleName() + " -o under a file";
      assertFileError(what, run, "cannot write output file " + out + ": " + plain
          + " is not a directory");
      assertFalse(what + " wrote a bitmap", chart.exists());

      run = run(dir, main, fileArgs(main, data, "", chart.getPath()));
      what = main.getSimpleName() + " -o ''";
      assertFileError(what, run, "cannot write output file: the name is empty");
      assertFalse(what + " wrote a bitmap", chart.exists());
    }
  }

  @Test
  public void testUnwritableBitmapLeavesNoOutput() throws Exception {
    // before, both printers wrote the -o file and then failed on -b with a stack trace (exit 1)
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      Path noDir = dir.resolve("no-such-dir");
      String chart = noDir.resolve("chart.png").toString();
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      // the default alphabet 4 and shingle size 2 give 16 shingles, so TSBitmapPrinter draws
      Run run = run(dir, main, "-d", data, "-o", out.getPath(), "-b", chart);
      String what = main.getSimpleName() + " -b in a missing directory";
      assertFileError(what, run, "cannot write bitmap file " + chart + ": no such directory "
          + noDir);
      assertFalse(what + " left a half-written output", out.exists());
    }
    // TSBitmapPrinter also draws for 64 shingles (alphabet 4, shingle size 3)
    Path dir = Files.createTempDirectory("jmotif-cli");
    File out = dir.resolve("out.txt").toFile();
    Path noDir = dir.resolve("no-such-dir");
    String chart = noDir.resolve("chart.png").toString();
    Run run = run(dir, TSBitmapPrinter.class, "-d", SERIES, "-o", out.getPath(), "-b", chart,
        "-a", "4", "-s", "3");
    assertFileError("64 shingles", run, "cannot write bitmap file " + chart
        + ": no such directory " + noDir);
    assertFalse("64 shingles left a half-written output", out.exists());
  }

  @Test
  public void testReadOnlyOutputIsAnErrorLine() throws Exception {
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      Path out = Files.writeString(dir.resolve("out.txt"), "old\n");
      Assume.assumeTrue("POSIX permissions", Files.getFileStore(out).supportsFileAttributeView(
          "posix"));
      Files.setPosixFilePermissions(out, PosixFilePermissions.fromString("r--r--r--"));
      Assume.assumeFalse("the file is still writable", Files.isWritable(out));
      File chart = dir.resolve("chart.png").toFile();
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      Run run = run(dir, main, fileArgs(main, data, out.toString(), chart.getPath()));
      String what = main.getSimpleName() + " -o read-only";
      assertFileError(what, run, "cannot write output file " + out + ": permission denied");
      assertEquals(what + " changed the output", "old\n", Files.readString(out));
      assertFalse(what + " wrote a bitmap", chart.exists());
    }
  }

  @Test
  public void testOtherErrorsAfterParsingAreErrorLines() throws Exception {
    // before, a window longer than the series ended in a SAXException stack trace in the
    // printers (exit 1)
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    String[][] cases = { { "-w", "100000" } };
    String[] messages = {
        "Unable to saxify via window, window size is greater than the timeseries length..." };
    for (Class<?> main : mains) {
      for (int c = 0; c < cases.length; c++) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        File chart = dir.resolve("chart.png").toFile();
        String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
        Run run = run(dir, main, "-d", data, "-o", out.getPath(), "-b", chart.getPath(),
            cases[c][0], cases[c][1]);
        String what = main.getSimpleName() + " " + String.join(" ", cases[c]);
        assertFileError(what, run, messages[c]);
        assertFalse(what + " wrote output", out.exists());
        assertFalse(what + " wrote a bitmap", chart.exists());
      }
    }
  }

  @Test
  public void testBitmapAlphabetSizeIsAnErrorLine() throws Exception {
    // before, the printers ended in a stack trace, exit 1: SAXException "Invalid alphabet size."
    // for 0, 1 and 21 to 26, ArrayIndexOutOfBoundsException for 27 and above, and
    // NegativeArraySizeException for a negative size
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      for (String a : new String[] { "1", "21", "27", "-1" }) {
        for (boolean dataExists : new boolean[] { true, false }) {
          Path dir = Files.createTempDirectory("jmotif-cli");
          File out = dir.resolve("out.txt").toFile();
          File chart = dir.resolve("chart.png").toFile();
          String data = !dataExists ? dir.resolve("no-such-file.txt").toString()
              : UCRdataBitmapPrinter.class == main ? UCR : SERIES;
          // shingle size 1 keeps the shingle count small for -a 27
          Run run = run(dir, main, "-d", data, "-o", out.getPath(), "-b", chart.getPath(), "-a",
              a, "-s", "1");
          String what = main.getSimpleName() + " -a " + a + (dataExists ? "" : ", no data file");
          assertUsageError(what, run, "alphabet size must be between 2 and 20, got " + a);
          assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
          assertFalse(what + " wrote output", out.exists());
          assertFalse(what + " wrote a bitmap", chart.exists());
        }
      }
    }
  }

  @Test
  public void testWindowSizeIsAnErrorLine() throws Exception {
    // before, -w 0 and a PAA size above the window failed in the PAA step: "PAA size can't be
    // greater than the timeseries size." with a stack trace (exit 255 from the converter, 1 from
    // the printers)
    String[][] bad = { { "-w", "0", "-p", "4" }, { "-w", "-1", "-p", "4" },
        { "-w", "3", "-p", "6" } };
    String[] message = { "window size must be > 0, got 0", "window size must be > 0, got -1",
        "PAA size must be between 1 and the window size (3), got 6" };
    for (Class<?> main : ALL_MAINS) {
      for (int i = 0; i < bad.length; i++) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        File chart = dir.resolve("chart.png").toFile();
        // the data file does not exist: only a check made before reading the data gives this
        String missing = dir.resolve("no-such-file.txt").toString();
        List<String> args = new ArrayList<String>(
            Arrays.asList(fileArgs(main, missing, out.getPath(), chart.getPath())));
        args.addAll(Arrays.asList(bad[i]));
        // the printers' shingle size must fit the PAA size
        if (SAXCLIConverter.class != main) {
          args.addAll(Arrays.asList("-s", "2"));
        }
        Run run = run(dir, main, args.toArray(new String[args.size()]));
        String what = main.getSimpleName() + " " + String.join(" ", bad[i]);
        assertUsageError(what, run, message[i]);
        assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
        assertFalse(what + " wrote output", out.exists());
      }
    }
  }

  @Test
  public void testPaaOneAboveTheWindowIsAnErrorLine() throws Exception {
    // the bound is exact: a PAA size one above the window size is the first one refused
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      String missing = dir.resolve("no-such-file.txt").toString();
      List<String> args = new ArrayList<String>(Arrays.asList(
          fileArgs(main, missing, out.getPath(), dir.resolve("chart.png").toString())));
      args.addAll(Arrays.asList("-w", "6", "-p", "7"));
      if (SAXCLIConverter.class != main) {
        args.addAll(Arrays.asList("-s", "2"));
      }
      Run run = run(dir, main, args.toArray(new String[args.size()]));
      String what = main.getSimpleName() + " -w 6 -p 7";
      assertUsageError(what, run, "PAA size must be between 1 and the window size (6), got 7");
      assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
      assertFalse(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testPaaEqualToTheWindowIsAccepted() throws Exception {
    // a PAA size equal to the window size is one point per segment, and the tools convert
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      File chart = dir.resolve("chart.png").toFile();
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      List<String> args = new ArrayList<String>(
          Arrays.asList(fileArgs(main, data, out.getPath(), chart.getPath())));
      args.addAll(Arrays.asList("-w", "6", "-p", "6"));
      if (SAXCLIConverter.class != main) {
        args.addAll(Arrays.asList("-a", "4", "-s", "2"));
      }
      Run run = run(dir, main, args.toArray(new String[args.size()]));
      String what = main.getSimpleName() + " -w 6 -p 6";
      assertEquals(what + " exit code, stderr:\n" + run.stderr, Integer.valueOf(0), run.exitCode);
      assertTrue(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testEmptyInputNameIsAnErrorLine() throws Exception {
    // without the check, an empty name is the working directory: "it is a directory"
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      Run run = run(dir, main, fileArgs(main, "", out.getPath(),
          dir.resolve("chart.png").toString()));
      String what = main.getSimpleName() + " -d ''";
      assertFileError(what, run, "cannot read input file: the name is empty");
      assertFalse(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testBitmapExtensionIsChecked() throws Exception {
    // before, a -b without an extension failed in HeatChart after -o was written (stack trace,
    // exit 1), and an extension without a writer for the chart wrote no bitmap and exited 0
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    String[][] cases = { { "chart", "the file name has no extension" },
        { "chart.xyz", "no image writer for the extension xyz" },
        { "chart.bmp", "no image writer for the extension bmp" } };
    for (Class<?> main : mains) {
      for (String[] c : cases) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        Path chart = dir.resolve(c[0]);
        String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
        // the default alphabet 4 and shingle size 2 give 16 shingles, so TSBitmapPrinter draws
        Run run = run(dir, main, "-d", data, "-o", out.getPath(), "-b", chart.toString());
        String what = main.getSimpleName() + " -b " + c[0];
        assertFileError(what, run, "cannot write bitmap file " + chart + ": " + c[1]);
        assertFalse(what + " wrote output", out.exists());
        assertFalse(what + " wrote a bitmap", Files.exists(chart));
      }
    }
  }

  @Test
  public void testReadOnlyDirectoryIsAnErrorLine() throws Exception {
    // a new -o or -b in a read-only directory; for -b, without the check the printers wrote -o
    // and then failed on the bitmap
    for (Class<?> main : ALL_MAINS) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      Path ro = Files.createDirectory(dir.resolve("ro"));
      Assume.assumeTrue("POSIX permissions", Files.getFileStore(ro).supportsFileAttributeView(
          "posix"));
      Files.setPosixFilePermissions(ro, PosixFilePermissions.fromString("r-xr-xr-x"));
      Assume.assumeFalse("the directory is still writable", Files.isWritable(ro));
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      String out = ro.resolve("out.txt").toString();
      Run run = run(dir, main, fileArgs(main, data, out, dir.resolve("chart.png").toString()));
      String what = main.getSimpleName() + " -o in a read-only directory";
      assertFileError(what, run, "cannot write output file " + out + ": permission denied");
      assertFalse(what + " wrote a bitmap", Files.exists(dir.resolve("chart.png")));
      if (SAXCLIConverter.class != main) {
        File okOut = dir.resolve("out.txt").toFile();
        String chart = ro.resolve("chart.png").toString();
        run = run(dir, main, "-d", data, "-o", okOut.getPath(), "-b", chart);
        what = main.getSimpleName() + " -b in a read-only directory";
        assertFileError(what, run, "cannot write bitmap file " + chart + ": permission denied");
        assertFalse(what + " left a half-written output", okOut.exists());
      }
    }
  }

  @Test
  public void testBitmapNotDrawnIsNotChecked() throws Exception {
    // TSBitmapPrinter draws only for 16 or 64 shingles; with 9 (alphabet 3, shingle size 2) it
    // writes no bitmap, so an unusable -b does not stop the run, as before
    for (String name : new String[] { "no-such-dir/chart.png", "chart", "chart.xyz" }) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      String chart = dir.resolve(name).toString();
      Run run = run(dir, TSBitmapPrinter.class, "-d", SERIES, "-o", out.getPath(), "-b", chart,
          "-a", "3", "-s", "2");
      assertEquals("-b " + name + " exit code, stderr:\n" + run.stderr, Integer.valueOf(0),
          run.exitCode);
      assertTrue("-b " + name + " wrote output", out.exists());
    }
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
            "normalization threshold must be finite and > 0, got " + Double.parseDouble(t));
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
  public void testConverterNeedsDataAndOut() throws Exception {
    // before, a missing --data or --out ended in a NullPointerException stack trace, exit 1
    Path dir = Files.createTempDirectory("jmotif-cli");
    File out = dir.resolve("out.txt").toFile();
    String[][] args = { { "-o", out.getPath() }, { "-d", SERIES }, { "-w", "10" } };
    String[] message = { "The following option is required: [--data | -d]",
        "The following option is required: [--out | -o]",
        "The following options are required: [--data | -d], [--out | -o]" };
    for (int i = 0; i < args.length; i++) {
      Run run = run(dir, SAXCLIConverter.class, args[i]);
      String what = "SAXCLIConverter " + String.join(" ", args[i]);
      assertUsageError(what, run, message[i]);
      assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
      assertTrue(what + ": first stderr line", run.stderr.startsWith("Error: " + message[i]));
      assertFalse(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testConverterSizesAreErrorLines() throws Exception {
    // before, -p 0 wrote empty words and exited 0, -p -1 threw NegativeArraySizeException, and
    // an alphabet size without cuts ended in a SAXException stack trace, exit 255
    String[][] bad = { { "-p", "0" }, { "-p", "-1" }, { "-a", "1" }, { "-a", "21" } };
    String[] message = { "PAA size must be > 0, got 0", "PAA size must be > 0, got -1",
        "alphabet size must be between 2 and 20, got 1",
        "alphabet size must be between 2 and 20, got 21" };
    for (int i = 0; i < bad.length; i++) {
      for (boolean dataExists : new boolean[] { true, false }) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        // with a data file that does not exist, only a check made before reading the data gives
        // this error; without it the missing file ends in a different error
        String data = dataExists ? SERIES : dir.resolve("no-such-file.txt").toString();
        List<String> args = new ArrayList<String>(Arrays.asList("-d", data, "-o", out.getPath()));
        args.addAll(Arrays.asList(bad[i]));
        Run run = run(dir, SAXCLIConverter.class, args.toArray(new String[args.size()]));
        String what = "SAXCLIConverter " + String.join(" ", bad[i])
            + (dataExists ? "" : ", no data file");
        assertUsageError(what, run, message[i]);
        assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
        assertFalse(what + " wrote output", out.exists());
      }
    }
  }

  @Test
  public void testConverterWindowLongerThanSeries() throws Exception {
    // before, a window longer than the series ended in a SAXException stack trace, exit 255
    Path dir = Files.createTempDirectory("jmotif-cli");
    Path series = dir.resolve("short.txt");
    Files.writeString(series, "1\n2\n3\n4\n5\n6\n7\n8\n9\n10\n");
    File out = dir.resolve("out.txt").toFile();
    for (String threads : new String[] { "1", "2" }) {
      Run run = run(dir, SAXCLIConverter.class, "-d", series.toString(), "-o", out.getPath(),
          "-w", "11", "-p", "2", "-t", threads);
      String what = "SAXCLIConverter -w 11 -t " + threads + " on 10 points";
      assertUsageError(what, run, "window size 11 is longer than the series (10 points)");
      assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
      assertFalse(what + " wrote output", out.exists());
    }
    // a window as long as the series gives one word
    Run run = run(dir, SAXCLIConverter.class, "-d", series.toString(), "-o", out.getPath(), "-w",
        "10", "-p", "2");
    assertEquals("-w 10, stderr:\n" + run.stderr, Integer.valueOf(0), run.exitCode);
    assertEquals(Arrays.asList("0, ac"), Files.readAllLines(out.toPath()));
  }

  @Test
  public void testShingleSizeOutOfRangeIsAnErrorLine() throws Exception {
    // before, -s 0 and -s -1 ended in StackOverflowError; a shingle longer than the PAA size gave
    // all-zero counts (TSBitmapPrinter, exit 0) or failed in the heat map after writing the output
    // (UCRdataBitmapPrinter)
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    String[][] bad = { { "-s", "0" }, { "-s", "-1" }, { "-p", "1" }, { "-p", "3", "-s", "4" } };
    String[] message = { "shingle size must be between 1 and the PAA size (6), got 0",
        "shingle size must be between 1 and the PAA size (6), got -1",
        "shingle size must be between 1 and the PAA size (1), got 2",
        "shingle size must be between 1 and the PAA size (3), got 4" };
    for (Class<?> main : mains) {
      for (int i = 0; i < bad.length; i++) {
        for (boolean dataExists : new boolean[] { true, false }) {
          Path dir = Files.createTempDirectory("jmotif-cli");
          File out = dir.resolve("out.txt").toFile();
          File chart = dir.resolve("chart.png").toFile();
          String data = !dataExists ? dir.resolve("no-such-file.txt").toString()
              : UCRdataBitmapPrinter.class == main ? UCR : SERIES;
          List<String> args = new ArrayList<String>(
              Arrays.asList("-d", data, "-o", out.getPath(), "-b", chart.getPath()));
          args.addAll(Arrays.asList(bad[i]));
          Run run = run(dir, main, args.toArray(new String[args.size()]));
          String what = main.getSimpleName() + " " + String.join(" ", bad[i])
              + (dataExists ? "" : ", no data file");
          assertUsageError(what, run, message[i]);
          assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
          assertFalse(what + " wrote output", out.exists());
          assertFalse(what + " wrote a bitmap", chart.exists());
        }
      }
    }
  }

  @Test
  public void testTooManyShinglesIsAnErrorLine() throws Exception {
    // before, the printers built every possible shingle and ran out of memory (20^6, 17^7) or
    // failed with "Requested array size exceeds VM limit" (20^10), each with a stack trace
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    String[][] bad = { { "-a", "20", "-s", "6" }, { "-a", "17", "-s", "7" },
        { "-a", "20", "-s", "10" }, { "-a", "2", "-s", "25" } };
    for (Class<?> main : mains) {
      for (String[] b : bad) {
        for (boolean dataExists : new boolean[] { true, false }) {
          Path dir = Files.createTempDirectory("jmotif-cli");
          File out = dir.resolve("out.txt").toFile();
          File chart = dir.resolve("chart.png").toFile();
          String data = !dataExists ? dir.resolve("no-such-file.txt").toString()
              : UCRdataBitmapPrinter.class == main ? UCR : SERIES;
          List<String> args = new ArrayList<String>(Arrays.asList("-d", data, "-o",
              out.getPath(), "-b", chart.getPath(), "-w", "30", "-p", "25"));
          args.addAll(Arrays.asList(b));
          Run run = run(dir, main, args.toArray(new String[args.size()]));
          String what = main.getSimpleName() + " " + String.join(" ", b)
              + (dataExists ? "" : ", no data file");
          assertUsageError(what, run, "alphabet size ^ shingle size must be at most 16777216"
              + " (2^24), got " + b[1] + "^" + b[3]);
          assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
          assertFalse(what + " wrote output", out.exists());
          assertFalse(what + " wrote a bitmap", chart.exists());
        }
      }
    }
  }

  @Test
  public void testEmptyUcrFileIsAnErrorLine() throws Exception {
    // before, an empty file ended in a NullPointerException trace ("shinglesSet" is null), exit 1
    String[] contents = { "", "\n  \n\t\n" };
    for (String content : contents) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      File chart = dir.resolve("chart.png").toFile();
      Path data = dir.resolve("empty.txt");
      Files.writeString(data, content, StandardCharsets.UTF_8);
      Run run = run(dir, UCRdataBitmapPrinter.class, "-d", data.toString(), "-o", out.getPath(),
          "-b", chart.getPath());
      String what = "UCRdataBitmapPrinter on a file of " + content.length() + " characters";
      assertFileError(what, run, "cannot use input file " + data + ": it has no series");
      assertFalse(what + " wrote output", out.exists());
      assertFalse(what + " wrote a bitmap", chart.exists());
    }
  }

  @Test
  public void testShingleSizeEqualToPaaSizeIsAccepted() throws Exception {
    // the upper bound is inclusive: a shingle as long as the SAX word is one shingle per word
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      File chart = dir.resolve("chart.png").toFile();
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      // PAA 2, alphabet 4, shingle 2: 16 shingles, so the printers also draw the bitmap
      Run run = run(dir, main, "-d", data, "-o", out.getPath(), "-b", chart.getPath(), "-p", "2",
          "-a", "4", "-s", "2");
      String what = main.getSimpleName() + " -p 2 -s 2";
      assertEquals(what + " exit code, stderr:\n" + run.stderr, Integer.valueOf(0), run.exitCode);
      assertTrue(what + " wrote output", out.exists());
      assertTrue(what + " wrote a bitmap", chart.exists());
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

  @Test
  public void testInfiniteThresholdIsAnErrorLine() throws Exception {
    // before, +Infinity was accepted and z-normalized every window to zeros (all middle letters)
    Class<?>[] mains = { SAXCLIConverter.class, TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      for (String t : new String[] { "Infinity", "-Infinity" }) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
        List<String> args = new ArrayList<String>(
            Arrays.asList("-d", data, "-o", out.getPath(), "--threshold", t));
        if (SAXCLIConverter.class != main) {
          args.addAll(Arrays.asList("-b", dir.resolve("chart.png").toString()));
        }
        Run run = run(dir, main, args.toArray(new String[args.size()]));
        String what = main.getSimpleName() + " --threshold " + t;
        // the message of a threshold <= 0
        assertUsageError(what, run, "normalization threshold must be finite and > 0, got " + t);
        assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
        assertFalse(what + " wrote output", out.exists());
      }
    }
  }

  /** A 200-point series as one value per line, or as a UCR row, with value {@code bad} at 5. */
  private static String seriesText(boolean ucr, String bad) {
    return seriesText(ucr, 5, bad);
  }

  /** As above, with the values {@code bad} from position {@code at} on. */
  private static String seriesText(boolean ucr, int at, String... bad) {
    StringBuilder sb = new StringBuilder();
    if (ucr) {
      sb.append("1");
    }
    for (int i = 0; i < 200; i++) {
      String v = i >= at && i < at + bad.length ? bad[i - at] : String.valueOf(Math.sin(i / 7.0));
      sb.append(ucr ? " " : "").append(v).append(ucr ? "" : "\n");
    }
    return sb.append(ucr ? "\n" : "").toString();
  }

  @Test
  public void testInfiniteSeriesIsAnErrorLine() throws Exception {
    // before, an infinite value was kept; its windows z-normalized to zeros (middle letters)
    Class<?>[] mains = { SAXCLIConverter.class, TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      for (String bad : new String[] { "Infinity", "-Infinity" }) {
        Path dir = Files.createTempDirectory("jmotif-cli");
        File out = dir.resolve("out.txt").toFile();
        boolean ucr = UCRdataBitmapPrinter.class == main;
        Path data = dir.resolve(ucr ? "inf_TRAIN" : "inf.txt");
        Files.writeString(data, seriesText(ucr, bad));
        List<String> args = new ArrayList<String>(Arrays.asList("-d", data.toString(), "-o",
            out.getPath(), "-w", "30", "-p", "4", "-a", "4"));
        if (SAXCLIConverter.class != main) {
          args.addAll(Arrays.asList("-b", dir.resolve("chart.png").toString()));
        }
        Run run = run(dir, main, args.toArray(new String[args.size()]));
        String what = main.getSimpleName() + " with " + bad + " in the data";
        assertUsageError(what, run, "series must be finite, got "
            + ("Infinity".equals(bad) ? "Inf" : "-Inf") + " at index 5");
        assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
        assertFalse(what + " wrote output", out.exists());
      }
    }
  }

  @Test
  public void testOverflowingFillIsAnErrorLine() throws Exception {
    // 1.7e308, NaN, -1.7e308 at 4 to 6: the fill at 5 overflows to -Infinity (ruling of
    // 2026-12-06); before, the run went on with it
    Class<?>[] mains = { SAXCLIConverter.class, TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      boolean ucr = UCRdataBitmapPrinter.class == main;
      Path data = dir.resolve(ucr ? "overflow_TRAIN" : "overflow.txt");
      Files.writeString(data, seriesText(ucr, 4, "1.7e308", "NaN", "-1.7e308"));
      List<String> args = new ArrayList<String>(Arrays.asList("-d", data.toString(), "-o",
          out.getPath(), "-w", "30", "-p", "4", "-a", "4"));
      if (SAXCLIConverter.class != main) {
        args.addAll(Arrays.asList("-b", dir.resolve("chart.png").toString()));
      }
      Run run = run(dir, main, args.toArray(new String[args.size()]));
      String what = main.getSimpleName() + " with an overflowing fill";
      assertUsageError(what, run, "series must be finite, got -Inf at index 5");
      assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
      assertFalse(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testBitmapPrintersNeedData() throws Exception {
    // before, a missing --data_in ended in a NullPointerException stack trace
    Class<?>[] mains = { TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      Run run = run(dir, main, "-o", out.getPath(), "-b", dir.resolve("chart.png").toString());
      String what = main.getSimpleName() + " without -d";
      assertUsageError(what, run, "The following option is required: [--data_in | -d]");
      assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
      assertFalse(what + " wrote output", out.exists());
    }
  }

  @Test
  public void testAtSignArgumentIsLiteral() throws Exception {
    // before, JCommander replaced @file by the arguments in that file, and the run converted
    Class<?>[] mains = { SAXCLIConverter.class, TSBitmapPrinter.class, UCRdataBitmapPrinter.class };
    for (Class<?> main : mains) {
      Path dir = Files.createTempDirectory("jmotif-cli");
      File out = dir.resolve("out.txt").toFile();
      String data = UCRdataBitmapPrinter.class == main ? UCR : SERIES;
      Path argsFile = dir.resolve("args.txt");
      List<String> args = new ArrayList<String>(Arrays.asList("-d", data, "-o", out.getPath()));
      if (SAXCLIConverter.class != main) {
        args.addAll(Arrays.asList("-b", dir.resolve("chart.png").toString()));
      }
      Files.write(argsFile, args, StandardCharsets.UTF_8);
      String at = "@" + argsFile;
      Run run = run(dir, main, at);
      String what = main.getSimpleName() + " " + at;
      assertUsageError(what, run, "unexpected argument: " + at);
      assertEquals(what + " exit code", 246, run.exitCode.intValue() & 0xFF);
      assertFalse(what + " wrote output", out.exists());
    }
  }
}
