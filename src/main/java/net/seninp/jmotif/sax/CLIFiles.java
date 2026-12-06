package net.seninp.jmotif.sax;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import net.seninp.util.HeatChart;

/**
 * File checks the command-line tools make after parsing their options and before they read or
 * write anything: a missing input or an output that cannot be written stops the run with one
 * error line, and no output is left half-written.
 */
public final class CLIFiles {

  private CLIFiles() {
    assert true;
  }

  /**
   * Checks that the input file exists, is not a directory and can be read.
   *
   * @param name the file name, as given on the command line.
   * @throws IOException if the file cannot be read; the message names it and says why.
   */
  public static void checkInput(String name) throws IOException {
    if (name.isEmpty()) {
      throw new IOException("cannot read input file: the name is empty");
    }
    Path path = Paths.get(name);
    String prefix = "cannot read input file " + name + ": ";
    if (!Files.exists(path)) {
      throw new IOException(prefix + "no such file");
    }
    if (Files.isDirectory(path)) {
      throw new IOException(prefix + "it is a directory");
    }
    if (!Files.isReadable(path)) {
      throw new IOException(prefix + "permission denied");
    }
  }

  /**
   * Checks that an output file can be written: it is a writable file, or it does not exist and
   * its directory exists and is writable. Nothing is created.
   *
   * @param name the file name, as given on the command line.
   * @param what what the file is, for the message: "output file" or "bitmap file".
   * @throws IOException if the file cannot be written; the message names it and says why.
   */
  public static void checkOutput(String name, String what) throws IOException {
    if (name.isEmpty()) {
      throw new IOException("cannot write " + what + ": the name is empty");
    }
    Path path = Paths.get(name);
    String prefix = "cannot write " + what + " " + name + ": ";
    if (Files.isDirectory(path)) {
      throw new IOException(prefix + "it is a directory");
    }
    if (Files.exists(path)) {
      if (!Files.isWritable(path)) {
        throw new IOException(prefix + "permission denied");
      }
      return;
    }
    Path dir = path.toAbsolutePath().getParent();
    if (null == dir || !Files.exists(dir)) {
      throw new IOException(prefix + "no such directory " + dir);
    }
    if (!Files.isDirectory(dir)) {
      throw new IOException(prefix + dir + " is not a directory");
    }
    if (!Files.isWritable(dir)) {
      throw new IOException(prefix + "permission denied");
    }
  }

  /**
   * Checks that a bitmap file can be written, as checkOutput does, and that its name is one
   * HeatChart.saveToFile can save to (see HeatChart.imageFormat).
   *
   * @param name the file name, as given on the command line.
   * @throws IOException if the file cannot be written or has no usable image extension.
   */
  public static void checkBitmap(String name) throws IOException {
    checkOutput(name, "bitmap file");
    try {
      HeatChart.imageFormat(new File(name));
    }
    catch (IOException e) {
      throw new IOException("cannot write bitmap file " + name + ": " + e.getMessage(), e);
    }
  }
}
