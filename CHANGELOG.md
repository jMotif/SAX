# Changelog

All notable changes to jmotif-sax are documented here.
This project adheres to [Semantic Versioning](https://semver.org/).
Dates are those of the release tags. The entries before 2.0.0 summarize the release
history the README held until December 2026.

## [Unreleased]

### Other
- **Version:** master is `2.1.1-SNAPSHOT`.

## [2.1.0] — 2026-12-06

### Results change
- **Standard deviation:** `TSProcessor.stDev` and HOT-SAX use a corrected two-pass formula. A
  flat window whose SD came out NaN (a constant 7.7 at most lengths, for example), or a
  window holding NaN or an infinity, now z-normalizes to zeros (middle letters), not NaN
  (first letters); other SDs move by up to 1.8e-9 relative (#45).
- **Approximation distances:** `approximationDistancePAA` and `approximationDistanceAlphabet`
  measure a window below the threshold as zeros, as the SAX words do; distances on such
  windows change, almost always downward (#47).
- **Breakpoints:** `NormalAlphabet.getCuts` returns the correctly rounded normal quantiles. A
  letter changes where a PAA value lies between an old and a new cut: 3 letters in 1.7
  million windows searched. jmotif-R 1.4.0 and saxpy 2.2.0 hard-code the same
  doubles (#53, #55).
- **Central lines and MINDIST tables:** `getCentralCuts` returns the correctly rounded
  quantiles, so `approximationDistanceAlphabet` moves by about 1e-15. `getDistanceMatrix` is
  computed from the cuts (jmotif-R's `sax_distance_matrix` holds the squares of the same
  values); most entries move, by up to 5.0e-7, and `saxMinDist` and EMMA's pruning with them
  (#54, #55).
- **NaN values are imputed** by linear interpolation, with the expression jmotif-R and saxpy
  use, in the `SAXProcessor` conversions, the searches and `ParallelSAXImplementation`.
  Callers of `znorm`, `paa`, the other `TSProcessor` helpers or `SAXWorker` must call
  `TSProcessor.interpolateNaN` first (#52).
- **Discord tolerance:** brute force and HOT-SAX stop before a discord with a
  nearest-neighbour distance below `DISCORD_TOLERANCE` (1e-9), as jmotif-R and saxpy do, and
  log one INFO line (#52).
- **EMMA ties** between single matches go to the lowest position (#53).
- **`TSProcessor.normOne`** scales to `(x - min) / (max - min)`; it divided by the maximum. A
  constant series gives zeros (#56).

### Now an error
- **The z-normalization threshold** must be finite and > 0: 0, a negative value, NaN and
  `+Infinity` throw `IllegalArgumentException`. Pass a small value such as 0.01 (#46, #52).
- **Infinite values** in a series, an imputed value that overflows, and a series of NaN only
  throw `IllegalArgumentException` in every method that imputes (#52, #53, #55).
- **Discord searches:** brute force and both `HOTSAXImplementation.series2Discords` throw
  `IllegalArgumentException` for a window below 1 or longer than the series, and for a
  discord count below 1. Callers that caught `SAXException` for a bad window must catch
  `IllegalArgumentException` (#45, #54, #58).
- **Other inputs:** `ts2saxViaWindowGlobalZNorm` and `ts2saxViaWindowSkipping` throw
  `SAXException` for a window longer than the series, and `TSProcessor.paa` for a PAA size
  below 1; `ts2String` and `num2char(double, double[])` throw `IllegalArgumentException` for
  26 or more cuts (#51). `HeatChart.saveToFile` throws `IOException` for a name without a
  writable image extension (#56).
- **Command-line tools:** `SAXCLIConverter`, `TSBitmapPrinter` and `UCRdataBitmapPrinter`
  print one `Error:` line and exit -10 (246 on Linux), writing nothing, for an unknown
  option, a stray argument, a missing required option, a bad option value, a bad value in
  the data (an infinity, a series of NaN only, an imputed value that overflows, or, in
  `UCRdataBitmapPrinter`, a value that does not parse), a file they cannot read or write, and
  an empty UCR file. Before, they ignored the problem or ran with the bad value and exited 0,
  or ended in a stack trace (#46, #48, #51, #52, #53, #55, #56, #58). `SAXCLIConverter` and
  `TSBitmapPrinter` still skip a line that does not parse, as 2.0.3 did.
- **Shingle cap:** the bitmap printers refuse alphabet size ^ shingle size above 2^24. For
  the largest accepted values `TSBitmapPrinter` needs about `-Xmx4g`; `UCRdataBitmapPrinter`
  needs more, and a file with many series can need a larger `-Xmx` (#58).

### Interface changes
- **`DiscordRecords.getMinDistance()`** returns the smallest distance and **`getTopHits(n)`**
  the `n` largest; they returned the largest and the `n` smallest (#53).
- **New:** `TSProcessor.interpolateNaN`, `checkFinite` and `checkNormalizationThreshold`,
  `DiscordRecords.DISCORD_TOLERANCE` and `HeatChart.imageFormat(File)` (#46, #52, #53, #56).
- **Command lines:** `--data` and `--out` (converter) and `-d` (printers) are required; an
  argument that starts with `@` is taken literally, not as an argument file; `--help` and
  `-h` print the usage and exit 0 (#48, #51, #52).
- **jcommander is optional** in the published POM. Projects that run the command-line tools
  from this library as a dependency must declare `com.beust:jcommander`; the jar with
  dependencies still bundles it (#54).
- **Public command-line support:** the classes `CLIFiles` and `UnknownArgumentValidator` and
  the field `SAXCLIParameters.help` are new (#48, #56).
- **jfreechart is a test dependency,** and the benchmarks in `net.seninp.jmotif.sax.tinker`
  moved to the test sources (#54).

### Fixes
- **Brute-force discords:** a window with no non-overlapping neighbour is skipped, not
  reported at `Double.MAX_VALUE`, so short series give fewer discords or none (#45).
- **Brute-force motifs** with no match give an empty motif at -1, not `NullPointerException`
  (#45).
- **`TSProcessor.max` and `UCRUtils.datasetStats`** are right for all-negative series; `max`
  and `min` of an empty array give negative and positive infinity (#45).
- **`ParallelSAXImplementation.process`** with fewer than 2 threads runs sequentially; 0
  threw `ArithmeticException` (#45).
- **`ts2saxByChunking`** positions no longer overflow `int` on long series with large PAA
  sizes (#51).
- **HOT-SAX** no longer overflows its registry size for a large discord count (#53).
- **EMMA** no longer runs out of memory at larger PAA and alphabet sizes (#53).

### Other
- **Jars:** the jar holds `META-INF/LICENSE` (the file is now `LICENSE`, was `LICENSE.txt`)
  and no longer `simplelogger.properties` or the benchmarks. The jar with dependencies
  (`-Psingle`) drops jfreechart: 0.28 MB and 218 entries, was 1.95 MB and 1,008 (#51, #54).
- **Javadoc:** `mvn javadoc:javadoc` passes, the release build fails on doclint errors, and
  the `SAXProcessor` entry points document zero windows and their exceptions (#50, #52, #54).
- **Version:** 2.1.0. Between 2.0.3 and this release master was `2.0.4-SNAPSHOT`; before, it
  carried the released `2.0.3` (#45).

Audit evidence, with numbers and reproductions: <https://github.com/jMotif/SAX/blob/master/notes/audit-2026-12.md>

## [2.0.3] — 2026-12-03

No public API changes.

### Fixed
- **Discords:** HOT-SAX and brute-force search now consider the last window (start
  `n - w`); it was skipped as a candidate and as a nearest neighbour, so a discord at
  the series tail, or one whose true neighbour is the tail window, came out wrong.
  Brute-force self-match exclusion is now `|i - j| < w` (was `<= w`), the same as
  HOT-SAX, jmotif-R and saxpy. Results now match saxpy's exact brute force on 300
  random-walk cases (was 8 HOT-SAX and 17 brute-force mismatches).

### Changed
- **HOT-SAX performance:** distances no longer copy and z-normalize each candidate
  window per call: per-window mean and SD are precomputed once, using the same
  arithmetic as `TSProcessor`, and the sum uses primitives. Early abandoning
  stops at the running nearest-neighbour distance. Discords, NN distances and
  distance-call counts are bit-identical to the previous code; search is ~3x faster.

## [2.0.2] — 2026-07-22

Maintenance and quality release on top of **2.0.1**. No public API changes.

### Changed
- **Build:** added a **PMD + SpotBugs** static-analysis quality gate (`-Pquality`); fixed
  resource leaks surfaced by the gate.
- **Dependencies:** `logback-classic` is now **test** scope only (runtime logging is the
  caller's responsibility).
- **Logging:** removed dead commented-out debug prints in `SAXProcessor`, `SAXWorker`, and
  `HOTSAXImplementation`.

### Fixed
- **`approximationDistance` z-norm threshold** is now consistent with `znorm()` (same
  `n_threshold` semantics).

### Performance
- **`TSProcessor` mean/var/stDev:** avoid `Integer` boxing in hot paths (#24).

### Docs
- README cross-links to GrammarViz 3.0 and the jMotif stack; badge URLs updated.

## [2.0.1] — 2026-07-09

Stack alignment release: depends on the 2.0.0 cross-implementation convention set
(population z-norm, fractional PAA, on-breakpoint symbol above the cut, z-normed discord
distance, lowest-index tie-break). Published to Maven Central.

### Changed
- **Parallel SAX** reuses its worker pool across `process()` calls and has `shutdown()`.
- **Errors:** parallel SAX throws `SAXException` on interruption, worker failure or timeout;
  it returned null or partial results.
- **API:** new `HOTSAXImplementation.series2Discords` overload that takes a `Random`; the
  deprecated `series2DiscordsDeprecated` is removed.
- **Build:** tighter Maven dependency scopes; JaCoCo 0.8.15.
- Cross-implementation checks live in
  [jmotif-conformance](https://github.com/jMotif/jmotif-conformance).

## [2.0.0] — 2026-06-26

First release of the aligned 2.x line. See git tag `jmotif-sax-2.0.0` and the
[jmotif-conformance](https://github.com/jMotif/jmotif-conformance) golden tests for
behavioral details shared with saxpy and jmotif-R.

(This entry was dated 2026-06-30, the day the GitHub release page was created; the tag
and the Maven Central upload are dated 2026-06-26.)

### Changed
- **Java 21:** the build targets Java 21 (was Java 8); consumers need JDK 21 or newer.
  Plugins refreshed (compiler 3.13, surefire 3.2.5, JaCoCo 0.8.13), SLF4J 2.0.9 and
  Logback 1.3.14, and the CI and publish workflows run on Java 21 and 25.
- **z-normalization** uses the population standard deviation (divide by `n`), as saxpy
  does; SAX words for values close to a breakpoint may differ from earlier releases.
- **Discords:** HOT-SAX and brute-force search compute distances on z-normalized
  subsequences, break ties by the lowest index, and exclude the trivial-match neighborhood
  of `±(windowSize - 1)`; discord positions and distances may differ from earlier releases.

### Fixed
- **EMMA:** removed an unsound early stop; ties are broken deterministically.
- **Parallel SAX:** fixed an order-dependent seam merge and a crash with one thread; the
  result matches the single-threaded conversion.

## [1.2.0] — 2021-12-28

- Maintenance release: SLF4J 1.7.32, Logback 1.2.10, JUnit 4.13.2, JCommander 1.78.
- CI moved from Travis CI to GitHub Actions; releases go to Maven Central through OSSRH,
  with a Javadoc jar.

## [1.1.5] — 2021-12-27

- Tagged and released on GitHub only; not published to Maven Central. 1.2.0 supersedes it.

## [1.1.4] — 2018-01-21

- EMMA: on a tie, choose the motif with the smallest variance.

## [1.1.3] — 2018-01-12

- Added an EMMA implementation with a *fake* ADM.
- Optimized some old code; some APIs changed.

## [1.1.2] — 2017-02-19

- Maintenance release; most changes are in the shingling routines, whose API was fitted
  to other projects.

## [1.1.1] — 2016-09-22

- Fixed a HOT-SAX parameter bug.

## [1.1.0] — 2016-08-31

- z-normalization of a series whose SD is below the threshold yields zeros.
- Released with [GrammarViz 3.0](https://github.com/GrammarViz2/grammarviz2_src).

## [1.0.10] — 2016-08-26

- Shingling and bitmap CLI fixes.
- SAX via chunking computes the right symbol indexes (thanks s-mckay!).

## [1.0.9] — 2016-08-22

- Fixed the discord size computation.
- HOT-SAX and brute-force search z-normalize subsequences in the distance computation.

## [1.0.8] — 2016-08-06

- Added shingling.

## [1.0.7] — 2016-03-10

- Removed the Logback dependencies.

## [1.0.5], [1.0.6] — 2015-10-31, 2015-11-23

- Added the discretization approximation error computation for the GrammarViz 3.0 work.

## [1.0.4] — 2015-10-29

- Fixed SAX via sliding window: the last window is now included.

## [1.0.3] — 2015-10-12

- Faster PAA.

## [1.0.1], [1.0.2] — 2015-10-06, 2015-10-09

- More tests, bug fixes, CI.

## [0.1.0 – 1.0.0] — 2015-05-06 to 2015-09-23

- The SAX code was cleaned up and split out of the old JMotif code base.
- Tags: 0.1.0 (2015-05-06), 0.3.0 (2015-06-12, not on Maven Central), 0.3.3 (2015-06-16),
  0.4.0 (2015-06-17), 0.5.0 (2015-06-20), 0.6.0 (2015-08-07), 0.7.0 (2015-09-03),
  0.8.0 (2015-09-04), 0.9.0 (2015-09-22), 1.0.0 (2015-09-23).
