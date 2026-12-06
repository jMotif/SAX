package net.seninp.jmotif.sax;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.datastructure.SAXRecords;
import net.seninp.jmotif.sax.parallel.ParallelSAXImplementation;

/**
 * This implements a simple CLI tool for ad-hoc SAX discretization.
 * 
 * @author Pavel Senin
 * 
 */
public final class SAXCLIConverter {

  private static final String CR = "\n";
  private static final String COMMA = ", ";

  /**
   * Constructor.
   */
  private SAXCLIConverter() {
    assert true;
  }

  /**
   * The main runnable.
   * 
   * @param args the command line parameters.
   */
  public static void main(String[] args) {

    SAXCLIParameters params = new SAXCLIParameters();
    JCommander jct = new JCommander(params);
    // no @file expansion: an argument that starts with @ is taken literally
    jct.setExpandAtSign(false);

    try {

      if (0 == args.length) {
        jct.usage();
      }
      else {
        
        jct.parse(args);
        if (params.help) {
          jct.usage();
          return;
        }

        // reject a bad threshold, PAA size or alphabet size before reading the data
        TSProcessor.checkNormalizationThreshold(SAXCLIParameters.SAX_NORM_THRESHOLD);
        NormalAlphabet na = new NormalAlphabet();
        checkSizes(SAXCLIParameters.SAX_PAA_SIZE, SAXCLIParameters.SAX_ALPHABET_SIZE,
            na.getMaxSize());
        checkWindowAndPaa(SAXCLIParameters.SAX_WINDOW_SIZE, SAXCLIParameters.SAX_PAA_SIZE);
        // and a missing input or an unwritable output before reading or writing anything
        CLIFiles.checkInput(SAXCLIParameters.IN_FILE);
        CLIFiles.checkOutput(SAXCLIParameters.OUT_FILE, "output file");

        // get params printed
        //
        StringBuffer sb = new StringBuffer(1024);
        sb.append("SAX CLI converter v.1").append(CR);
        sb.append("parameters:").append(CR);

        sb.append("  input file:                  ").append(SAXCLIParameters.IN_FILE).append(CR);
        sb.append("  output file:                 ").append(SAXCLIParameters.OUT_FILE).append(CR);
        sb.append("  SAX sliding window size:     ").append(SAXCLIParameters.SAX_WINDOW_SIZE)
            .append(CR);
        sb.append("  SAX PAA size:                ").append(SAXCLIParameters.SAX_PAA_SIZE)
            .append(CR);
        sb.append("  SAX alphabet size:           ").append(SAXCLIParameters.SAX_ALPHABET_SIZE)
            .append(CR);
        sb.append("  SAX numerosity reduction:    ").append(SAXCLIParameters.SAX_NR_STRATEGY)
            .append(CR);
        sb.append("  SAX normalization threshold: ").append(SAXCLIParameters.SAX_NORM_THRESHOLD)
            .append(CR);
        sb.append("  threads to use:              ").append(SAXCLIParameters.THREADS_NUM)
            .append(CR);

        String dataFName = SAXCLIParameters.IN_FILE;
        double[] ts = TSProcessor.readFileColumn(dataFName, 0, 0);
        checkWindowSize(SAXCLIParameters.SAX_WINDOW_SIZE, ts.length);

        Integer slidingWindowSize = Integer.valueOf(SAXCLIParameters.SAX_WINDOW_SIZE);
        Integer paaSize = Integer.valueOf(SAXCLIParameters.SAX_PAA_SIZE);
        Integer alphabetSize = Integer.valueOf(SAXCLIParameters.SAX_ALPHABET_SIZE);

        NumerosityReductionStrategy nrStrategy = SAXCLIParameters.SAX_NR_STRATEGY;

        Double nThreshold = SAXCLIParameters.SAX_NORM_THRESHOLD;

        SAXProcessor sp = new SAXProcessor();

        Integer threadsNum = SAXCLIParameters.THREADS_NUM;
        
        SAXRecords res = null;

        if (threadsNum > 1) {
          ParallelSAXImplementation ps = new ParallelSAXImplementation();
          try {
            res = ps.process(ts, threadsNum, slidingWindowSize, paaSize, alphabetSize, nrStrategy,
                nThreshold);
          }
          finally {
            ps.shutdown();
          }
        }
        else {
          res = sp.ts2saxViaWindow(ts, slidingWindowSize, paaSize, na.getCuts(alphabetSize),
              nrStrategy, nThreshold);
        }

        ArrayList<Integer> indexes = new ArrayList<Integer>();
        indexes.addAll(res.getIndexes());
        Collections.sort(indexes);

        try (BufferedWriter bw = new BufferedWriter(
            new FileWriter(new File(SAXCLIParameters.OUT_FILE)))) {
          for (Integer idx : indexes) {
            bw.write(idx + COMMA + String.valueOf(res.getByIndex(idx).getPayload()) + CR);
          }
        }

      }
    }
    catch (IllegalArgumentException | ParameterException e) {
      // bad input or an unknown option: one error line and the usage on stderr, no stack trace
      StringBuilder usage = new StringBuilder();
      jct.getUsageFormatter().usage(usage);
      System.err.println("Error: " + e.getMessage());
      System.err.print(usage);
      System.exit(-10);
    }
    catch (IOException | SAXException e) {
      // an input or output file the run cannot use: one error line, no usage, no stack trace
      System.err.println("Error: " + e.getMessage());
      System.exit(-10);
    }

  }

  /**
   * Checks the PAA and alphabet sizes. PAA size 0 wrote empty words and exited 0, -1 threw
   * NegativeArraySizeException; an alphabet size without cuts threw SAXException.
   *
   * @param paaSize the PAA size.
   * @param alphabetSize the alphabet size.
   * @param maxAlphabetSize the largest alphabet size the alphabet has cuts for.
   * @throws IllegalArgumentException if a size is out of range.
   */
  static void checkSizes(int paaSize, int alphabetSize, int maxAlphabetSize) {
    if (paaSize < 1) {
      throw new IllegalArgumentException("PAA size must be > 0, got " + paaSize);
    }
    if (alphabetSize < 2 || alphabetSize > maxAlphabetSize) {
      throw new IllegalArgumentException(
          "alphabet size must be between 2 and " + maxAlphabetSize + ", got " + alphabetSize);
    }
  }

  /**
   * Checks the window size and that the PAA size fits in it. -w 0, or a PAA size above the
   * window size, failed in the PAA step with "PAA size can't be greater than the timeseries
   * size" and a stack trace.
   *
   * @param windowSize the sliding window size.
   * @param paaSize the PAA size, already checked to be > 0.
   * @throws IllegalArgumentException if the window size is below 1 or below the PAA size.
   */
  static void checkWindowAndPaa(int windowSize, int paaSize) {
    if (windowSize < 1) {
      throw new IllegalArgumentException("window size must be > 0, got " + windowSize);
    }
    if (paaSize > windowSize) {
      throw new IllegalArgumentException("PAA size must be between 1 and the window size ("
          + windowSize + "), got " + paaSize);
    }
  }

  /**
   * Checks that the window fits in the series; a longer one threw SAXException.
   *
   * @param windowSize the sliding window size.
   * @param seriesLength the number of points read.
   * @throws IllegalArgumentException if the window is longer than the series.
   */
  static void checkWindowSize(int windowSize, int seriesLength) {
    if (windowSize > seriesLength) {
      throw new IllegalArgumentException("window size " + windowSize
          + " is longer than the series (" + seriesLength + " points)");
    }
  }

}
