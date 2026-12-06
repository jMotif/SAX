package net.seninp.jmotif.sax.bitmap;

import java.awt.Dimension;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Map;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import net.seninp.jmotif.sax.CLIFiles;
import net.seninp.jmotif.sax.SAXException;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.util.HeatChart;

/**
 * Converts a single timeseries into a vector of values that represent occurrence frequencies of
 * n-grams.
 *
 * @author psenin
 */
public class TSBitmapPrinter {

  // formatting parameters
  //
  // private static final DecimalFormatSymbols otherSymbols = new DecimalFormatSymbols(Locale.US);
  // private static DecimalFormat df = new DecimalFormat("0.000000", otherSymbols);
  // and some constants
  private static final String QUOTE = "\'";
  private static final String COMMA = ",";
  private static final String CR = "\n";

  // classes needed for the workflow
  //
  private static final TSProcessor tsp = new TSProcessor();
  private static final SAXProcessor sp = new SAXProcessor();

  // private static final NormalAlphabet na = new NormalAlphabet();

  // logging stuff
  //
  private static final Logger LOGGER = LoggerFactory.getLogger(TSBitmapPrinter.class);

  public static void main(String[] args) throws SAXException, IOException {

    BitmapParameters params = new BitmapParameters();
    JCommander jct = new JCommander(params);
    // no @file expansion: an argument that starts with @ is taken literally
    jct.setExpandAtSign(false);

    try {
      convert(jct, params, args);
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

  private static void convert(JCommander jct, BitmapParameters params, String[] args)
      throws SAXException, IOException {

    if (0 == args.length) {
      jct.usage();
    }
    else {
      
      jct.parse(args);
      if (params.help) {
        jct.usage();
        return;
      }

      // reject a bad threshold, PAA, shingle, alphabet or window size, or too many shingles,
      // before reading the data
      TSProcessor.checkNormalizationThreshold(BitmapParameters.SAX_NORM_THRESHOLD);
      BitmapParameters.checkPaaSize(BitmapParameters.SAX_PAA_SIZE);
      BitmapParameters.checkShingleSize(BitmapParameters.SHINGLE_SIZE,
          BitmapParameters.SAX_PAA_SIZE);
      BitmapParameters.checkAlphabetSize(BitmapParameters.SAX_ALPHABET_SIZE,
          new NormalAlphabet().getMaxSize());
      BitmapParameters.checkShingleCount(BitmapParameters.SAX_ALPHABET_SIZE,
          BitmapParameters.SHINGLE_SIZE);
      BitmapParameters.checkWindowSize(BitmapParameters.SAX_WINDOW_SIZE,
          BitmapParameters.SAX_PAA_SIZE);
      // and a missing input or an unwritable output before reading or writing anything; the
      // bitmap is drawn only for 16 or 64 shingles, so -b is checked only then
      CLIFiles.checkInput(BitmapParameters.IN_FILE);
      CLIFiles.checkOutput(BitmapParameters.OUT_FILE, "output file");
      long count = shingleCount(BitmapParameters.SAX_ALPHABET_SIZE, BitmapParameters.SHINGLE_SIZE);
      if (null != BitmapParameters.BITMAP_FILE && (16 == count || 64 == count)) {
        CLIFiles.checkBitmap(BitmapParameters.BITMAP_FILE);
      }

      // get params printed
      //
      StringBuffer sb = new StringBuffer(1024);
      sb.append("SAXBitmap CLI converter v.0.1").append(CR);
      sb.append("parameters:").append(CR);

      sb.append("  input file:                  ").append(BitmapParameters.IN_FILE).append(CR);
      sb.append("  output file:                 ").append(BitmapParameters.OUT_FILE).append(CR);
      sb.append("  SAX sliding window size:     ").append(BitmapParameters.SAX_WINDOW_SIZE)
          .append(CR);
      sb.append("  SAX PAA size:                ").append(BitmapParameters.SAX_PAA_SIZE).append(CR);
      sb.append("  SAX alphabet size:           ").append(BitmapParameters.SAX_ALPHABET_SIZE)
          .append(CR);
      sb.append("  SAX numerosity reduction:    ").append(BitmapParameters.SAX_NR_STRATEGY)
          .append(CR);
      sb.append("  SAX normalization threshold: ").append(BitmapParameters.SAX_NORM_THRESHOLD)
          .append(CR);

      sb.append("  Bitmap shingle size:         ").append(BitmapParameters.SHINGLE_SIZE).append(CR);

      if (null == BitmapParameters.BITMAP_FILE) {
        sb.append("  No bitmap will be produced").append(BitmapParameters.SHINGLE_SIZE).append(CR);
      }
      else {
        sb.append("  Bitmap filename specified: ").append(BitmapParameters.BITMAP_FILE).append(CR);
      }

      sb.append(CR);
      LOGGER.info("{}", sb.toString());

      // read the file
      //
      double[] data = tsp.readTS(BitmapParameters.IN_FILE, 0);
      LOGGER.info("read {} points from {}", +data.length, BitmapParameters.IN_FILE);

      Map<String, Integer> shingledData = sp.ts2Shingles(data, BitmapParameters.SAX_WINDOW_SIZE,
          BitmapParameters.SAX_PAA_SIZE, BitmapParameters.SAX_ALPHABET_SIZE,
          BitmapParameters.SAX_NR_STRATEGY, BitmapParameters.SAX_NORM_THRESHOLD,
          BitmapParameters.SHINGLE_SIZE);

      LOGGER.info("writing output...");

      StringBuilder shingles = new StringBuilder(
          BitmapParameters.SHINGLE_SIZE * (shingledData.size() + 2));
      StringBuilder freqs = new StringBuilder(
          BitmapParameters.SHINGLE_SIZE * (shingledData.size() + 2));
      TreeSet<String> keys = new TreeSet<String>(shingledData.keySet());
      for (String shingle : keys) {
        shingles.append(QUOTE).append(shingle).append(QUOTE).append(COMMA);
        freqs.append(shingledData.get(shingle)).append(COMMA);
      }

      try (BufferedWriter bw = new BufferedWriter(
          new FileWriter(new File(BitmapParameters.OUT_FILE)))) {
        bw.write(shingles.delete(shingles.length() - 1, shingles.length()).toString());
        bw.write(CR);
        bw.write(freqs.delete(freqs.length() - 1, freqs.length()).toString());
        bw.write(CR);
      }

      if (null == BitmapParameters.BITMAP_FILE) {
        System.exit(10); // NOPMD - exit code kept as it was in main; convert runs only from main
      }

      if (16 == shingledData.size()) {
        double[][] heatmapData = new double[4][4];
        int counter = 0;
        for (String shingle : keys) {
          Integer value = shingledData.get(shingle);
          heatmapData[counter / 4][counter % 4] = value;
          counter++;
        }
        HeatChart chart = new HeatChart(heatmapData);
        chart.setAxisThickness(0);
        chart.setTitle(BitmapParameters.IN_FILE);
        chart.setCellSize(new Dimension(64, 64));
        chart.saveToFile(new File(BitmapParameters.BITMAP_FILE));
      }
      else if (64 == shingledData.size()) {
        double[][] heatmapData = new double[8][8];
        int counter = 0;
        for (String shingle : keys) {
          Integer value = shingledData.get(shingle);
          heatmapData[counter / 8][counter % 8] = value;
          counter++;
        }
        HeatChart chart = new HeatChart(heatmapData);
        chart.setAxisThickness(0);
        chart.setTitle(BitmapParameters.IN_FILE);
        chart.setCellSize(new Dimension(32, 32));
        chart.saveToFile(new File(BitmapParameters.BITMAP_FILE));
      }
      else {
        LOGGER.error("Bitmap is produced for 16 or 64 shingles only.");
      }

      LOGGER.info("done!");

    }

  }

  /**
   * The number of shingles ts2Shingles returns: every word of the shingle size over the
   * alphabet, capped above 64.
   *
   * @param alphabetSize the alphabet size.
   * @param shingleSize the shingle size.
   * @return alphabetSize to the power shingleSize, or 65 if that is more than 64.
   */
  private static long shingleCount(int alphabetSize, int shingleSize) {
    long count = 1;
    for (int i = 0; i < shingleSize && count <= 64; i++) {
      count = count * alphabetSize;
    }
    return Math.min(count, 65);
  }

}
