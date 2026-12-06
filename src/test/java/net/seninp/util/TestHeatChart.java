package net.seninp.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

/**
 * HeatChart.saveToFile and the name check it shares with the command-line tools: before, a name
 * whose extension has no writer for the chart (bmp, or an unknown one) wrote nothing and
 * returned normally.
 */
public class TestHeatChart {

  private static HeatChart chart() {
    return new HeatChart(new double[][] { { 1, 2 }, { 3, 4 } });
  }

  @Test
  public void testImageFormat() throws IOException {
    assertEquals("png", HeatChart.imageFormat(new File("a/chart.png")));
    assertEquals("JPG", HeatChart.imageFormat(new File("chart.JPG")));
    assertEquals("jpeg", HeatChart.imageFormat(new File("chart.jpeg")));
    assertEquals("gif", HeatChart.imageFormat(new File("chart.gif")));
    String[][] bad = { { "chart", "the file name has no extension" },
        { "chart.", "the file name has no extension" },
        { "chart.xyz", "no image writer for the extension xyz" },
        { "chart.bmp", "no image writer for the extension bmp" } };
    for (String[] b : bad) {
      try {
        HeatChart.imageFormat(new File(b[0]));
        fail(b[0] + " accepted");
      }
      catch (IOException e) {
        assertEquals(b[0], b[1], e.getMessage());
      }
    }
  }

  @Test
  public void testSaveToFile() throws IOException {
    Path dir = Files.createTempDirectory("jmotif-heatchart");
    chart().saveToFile(dir.resolve("chart.png").toFile());
    assertTrue("png written", Files.size(dir.resolve("chart.png")) > 0);
    chart().saveToFile(dir.resolve("chart.jpg").toFile());
    assertTrue("jpg written", Files.size(dir.resolve("chart.jpg")) > 0);
    chart().saveToFile(dir.resolve("chart.jpeg").toFile());
    assertTrue("jpeg written", Files.size(dir.resolve("chart.jpeg")) > 0);
    for (String name : new String[] { "chart.bmp", "chart.xyz" }) {
      try {
        chart().saveToFile(dir.resolve(name).toFile());
        fail(name + " returned normally");
      }
      catch (IOException e) {
        assertFalse(name + " left a file", Files.exists(dir.resolve(name)));
      }
    }
  }
}
