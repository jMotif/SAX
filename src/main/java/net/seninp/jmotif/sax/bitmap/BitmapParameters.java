package net.seninp.jmotif.sax.bitmap;

import java.util.ArrayList;
import java.util.List;
import com.beust.jcommander.Parameter;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.UnknownArgumentValidator;

/**
 * Parameters accepted by the bitmap printer and their default values.
 * 
 * @author psenin
 * 
 */
public class BitmapParameters {

  // general setup
  //
  @Parameter(validateWith = UnknownArgumentValidator.class)
  public List<String> parameters = new ArrayList<String>();

  @Parameter(names = "--verbose", description = "Level of verbosity")
  public Integer verbose = 1;

  @Parameter(names = { "--help", "-h" }, help = true)
  public boolean help;

  // dataset
  //
  @Parameter(names = { "--data_in", "-d" }, description = "The input file name", required = true)
  public static String IN_FILE;

  // output
  //
  @Parameter(names = { "--data_out", "-o" }, description = "The output file name")
  public static String OUT_FILE = "shingling_out.txt";

  @Parameter(names = { "--bitmap_out", "-b" }, description = "The bitmap output file name")
  public static String BITMAP_FILE = "my-chart.png";

  // discretization parameters
  //
  @Parameter(names = { "--window_size", "-w" }, description = "Sliding window size")
  public static int SAX_WINDOW_SIZE = 30;

  @Parameter(names = { "--word_size", "-p" }, description = "PAA word size")
  public static int SAX_PAA_SIZE = 6;

  @Parameter(names = { "--alphabet_size", "-a" }, description = "SAX alphabet size")
  public static int SAX_ALPHABET_SIZE = 4;

  @Parameter(names = "--strategy", description = "Numerosity reduction strategy")
  public static NumerosityReductionStrategy SAX_NR_STRATEGY = NumerosityReductionStrategy.NONE;

  @Parameter(names = "--threshold", description = "Normalization threshold, finite and > 0")
  public static double SAX_NORM_THRESHOLD = 0.01;

  // shingling parameter
  //
  @Parameter(names = { "--shingle_size",
      "-s" }, description = "Shingle size (i.e. Level in terms of the original article)")
  public static int SHINGLE_SIZE = 2;

  /**
   * Checks the PAA size. At 0 every SAX word is empty and the printers wrote output from them; at
   * -1 the PAA step threw NegativeArraySizeException.
   *
   * @param paaSize the PAA size.
   * @throws IllegalArgumentException if the PAA size is below 1.
   */
  static void checkPaaSize(int paaSize) {
    if (paaSize < 1) {
      throw new IllegalArgumentException("PAA size must be > 0, got " + paaSize);
    }
  }

  /**
   * Checks the shingle size against the PAA size. A shingle longer than the SAX word gave all-zero
   * counts (and in UCRdataBitmapPrinter a failure in the heat map after writing the output); 0 and
   * below ended in StackOverflowError.
   *
   * @param shingleSize the shingle size.
   * @param paaSize the PAA size.
   * @throws IllegalArgumentException if the shingle size is below 1 or above the PAA size.
   */
  static void checkShingleSize(int shingleSize, int paaSize) {
    if (shingleSize < 1 || shingleSize > paaSize) {
      throw new IllegalArgumentException("shingle size must be between 1 and the PAA size ("
          + paaSize + "), got " + shingleSize);
    }
  }

}
