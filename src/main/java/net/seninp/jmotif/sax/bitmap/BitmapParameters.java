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

  /**
   * The largest alphabet size to the power of the shingle size the printers accept, 2^24. The
   * printers hold every possible shingle in memory. At 2^24 TSBitmapPrinter ran with a 4 GB heap
   * and not with 3 GB at alphabet 2 and shingle 24 (the longest shingles), and with 3 GB at 4^12,
   * 8^8 and 16^6. UCRdataBitmapPrinter keeps the counts of every series, so its heap also grows
   * with the number of series (ruling of 2026-12-06).
   */
  static final long MAX_SHINGLES = 1L << 24;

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
  @Parameter(names = { "--shingle_size", "-s" }, description = "Shingle size (i.e. Level in terms"
      + " of the original article); alphabet size ^ shingle size must be at most 16777216 (2^24),"
      + " since every possible shingle is held in memory. At the limit TSBitmapPrinter needs a 4 GB"
      + " heap (-Xmx4g); UCRdataBitmapPrinter needs more, growing with the number of series, so a"
      + " file with many series can need a larger -Xmx")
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
   * Checks the alphabet size, with the converter's message. An alphabet size without cuts threw
   * SAXException, 27 and above ArrayIndexOutOfBoundsException and a negative one
   * NegativeArraySizeException, each with a stack trace.
   *
   * @param alphabetSize the alphabet size.
   * @param maxAlphabetSize the largest alphabet size the alphabet has cuts for.
   * @throws IllegalArgumentException if the alphabet size is out of range.
   */
  static void checkAlphabetSize(int alphabetSize, int maxAlphabetSize) {
    if (alphabetSize < 2 || alphabetSize > maxAlphabetSize) {
      throw new IllegalArgumentException(
          "alphabet size must be between 2 and " + maxAlphabetSize + ", got " + alphabetSize);
    }
  }

  /**
   * Checks the window size and that the PAA size fits in it, with the converter's messages. -w 0,
   * or a PAA size above the window size, failed in the PAA step.
   *
   * @param windowSize the sliding window size.
   * @param paaSize the PAA size, already checked to be > 0.
   * @throws IllegalArgumentException if the window size is below 1 or below the PAA size.
   */
  static void checkWindowSize(int windowSize, int paaSize) {
    if (windowSize < 1) {
      throw new IllegalArgumentException("window size must be > 0, got " + windowSize);
    }
    if (paaSize > windowSize) {
      throw new IllegalArgumentException("PAA size must be between 1 and the window size ("
          + windowSize + "), got " + paaSize);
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

  /**
   * Checks that the number of possible shingles, alphabet size ^ shingle size, is at most
   * {@link #MAX_SHINGLES}. The printers build every one of them before reading the data; above
   * the limit they ran out of memory, or failed with "Requested array size exceeds VM limit", with
   * a stack trace.
   *
   * @param alphabetSize the alphabet size, already checked to be at least 2.
   * @param shingleSize the shingle size, already checked to be at least 1.
   * @return alphabet size ^ shingle size.
   * @throws IllegalArgumentException if alphabet size ^ shingle size is above the limit.
   */
  static long checkShingleCount(int alphabetSize, int shingleSize) {
    long count = 1;
    for (int i = 0; i < shingleSize; i++) {
      count = count * alphabetSize;
      if (count > MAX_SHINGLES) {
        throw new IllegalArgumentException("alphabet size ^ shingle size must be at most "
            + MAX_SHINGLES + " (2^24), got " + alphabetSize + "^" + shingleSize);
      }
    }
    return count;
  }

}
