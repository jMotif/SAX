# Changelog

All notable changes to jmotif-sax are documented here.
This project adheres to [Semantic Versioning](https://semver.org/).
Dates are those of the release tags. The entries before 2.0.0 summarize the release
history kept in the README.

## [Unreleased]

### Fixed
- **Flat windows gave NaN (SAX-2):** `TSProcessor.stDev` used the one-pass formula
  `sqrt((n*sum(x^2) - sum(x)^2) / n^2)` in 2.0.0 to 2.0.3; 0.1.0 to 1.2.0 divide by `n(n-1)`
  instead (the sample SD). Every release has the same numerator. On a constant
  window the subtraction cancels, and for ordinary values it went negative: at lengths
  20 to 256, 7.7 gave NaN at 183 of 237 lengths, 3.3 at 122 and 30.4 at 91. `znorm` then
  returned all NaN (its `sd < threshold` test is false for NaN) and SAX mapped the window
  to the first letter (`aaaa` where the below-threshold zeros give `cccc`). Brute-force
  discord search reported such a window as the top discord at distance 1.797e308; HOT-SAX
  skipped it. `stDev` and HOT-SAX's precomputed window statistics now use the corrected
  two-pass formula: the mean first, then `var = (sum(d^2) - sum(d)^2 / n) / n` over the
  deviations `d`, clamped at 0. A plain two-pass SD equals the rounding error of the mean on
  a constant window, which reached the 0.01 threshold for non-integer constants of about
  1e12 and above (for example 1e13 + 0.1 at n = 100 gave SD 0.0176 and the word `aaaa`);
  the correction term removes it. The SD of a constant window came out exactly 0 in every
  case measured: 7.7, 3.3, 30.4, 0.1, 10000.3 and 12345.678 at every length from 20 to
  1000, and 9 constants from 1.2e8 to 1e15 at 5 lengths from 20 to 1000 (45 cases).
  `znorm` and HOT-SAX treat a NaN SD as below the threshold, so a window that holds a NaN
  or an infinite value now z-normalizes to zeros (middle letters) instead of all NaN
  (first letters).
  **Results change:** SDs move by up to 1.8e-9 relative on the repository's test data
  (`ann_gun_CentroidA1.csv`, w = 30), each toward the exact value, and discord distances
  by up to 9.2e-12 relative (`TEK14.txt`). The top discord of the full ECG series
  (`ecg0606_1.csv`, w = 100) moves from 5.279080006170648 to 5.2790800061718395. SAX
  words change where a PAA value lies within about 5e-17 of the 0 breakpoint and its
  rounding sign flips: 1 to 6 windows per setting on `TEK14.txt` and 2 to 18 on
  `300_signal1.txt`, none on `ecg0606_1.csv`. HOT-SAX distance-call counts change with
  them (`TEK14.txt`, w = 128, NONE: 885429 to 887538 for the first discord). All 74
  discord positions checked on the test data are unchanged. Series with flat stretches
  get different SAX words and discords: flat windows now take part as nearest neighbours,
  at distance sqrt(w) from any non-flat window, so a discord's nearest neighbour can now be a
  flat window.
- **Brute-force discords on short series (SAX-1):** when `w <= n <= 3w-2` some windows
  have no non-overlapping neighbour; since 0.9.0 (2015) brute force reported one of them as a
  discord at distance `Double.MAX_VALUE` (1.797e308). It now skips them, as HOT-SAX does,
  and returns fewer discords, or none, when no other window qualifies. A series shorter
  than the window is now rejected (with `IllegalArgumentException`; see "Discord searches
  check the window" below); it threw a `RuntimeException` for `n <= w-2` and returned nothing
  for `n = w-1`.
- **Brute-force motifs with no match (SAX-3):** `series2BruteForceMotifs` threw
  `NullPointerException` when no window had a match in range; it now returns an empty
  motif at location -1, as EMMA does.
- **Max of negative series (SAX-6):** `TSProcessor.max` and `UCRUtils.datasetStats` started
  the maximum at `Double.MIN_VALUE`, the smallest positive double, so an all-negative series
  reported a max of 4.9E-324. They now start at negative infinity, and the minimum at
  positive infinity (it started at `Double.MAX_VALUE`, wrong only for a series of
  `+Infinity`). `max` of an empty array now returns negative infinity (was 4.9E-324) and
  `min` positive infinity (was 1.797e308). In 2.0.3 `TSProcessor.normOne` of an all-negative
  series divided by 4.9E-324 and returned -Infinity (or values such as -2e303 for magnitudes
  below 1e-15); it now scales min to max, see "`TSProcessor.normOne` scales min to max" under
  Changed.
- **`ParallelSAXImplementation.process` with 0 threads (SAX-27):** it divided by the thread
  count before checking it and threw `ArithmeticException`. Any count below 2 now runs the
  sequential implementation, as -1 and 1 already did.
- **Approximation distance on flat windows:** `SAXProcessor.approximationDistancePAA` and
  `approximationDistanceAlphabet` z-normalized a window only when its SD reached the
  threshold and otherwise measured the raw window. That matched `znorm` until 1.1.0, when
  `znorm` began returning zeros below the threshold (commit 246a842, 2016-08-29); since then
  the distance on a flat or near-flat window measured values the SAX word does not encode,
  and a window holding NaN or an infinite value made the whole result NaN (the alphabet
  distance infinite for an infinite value). 2.0.2 aligned
  only the threshold comparison (`>` to `>=`). Both methods now always call `znorm`, so a
  window below the threshold, or with a NaN SD, counts as zeros, as it does in the SAX words.
  **Results change** wherever a window's SD is below the threshold, almost always downward.
  On `ecg0606_1.csv` at threshold 0.01, 247 of 2,290 windows are below it at w = 10, 14 at
  w = 20 and none from w = 30; over the GrammarViz sampler grid (w 10 to 200, PAA 2 to 10,
  alphabet 2 to 10) 162 of 1,620 alphabet distances change, by up to 0.53 (87%), and 17 of
  180 PAA distances, by up to 4.6e-4 (0.14%). At threshold 0.05, 567 alphabet and 62 PAA
  distances change. In 50 seeded 1,000-point random walks with a constant stretch of 150
  points and a stretch of 100 points with 1e-6 noise, every alphabet distance with w <= 150
  changes, by up to 9.4; the PAA distance changes by at most 1.8e-5 relative, since a
  constant raw window already gave 0. In jmotif-gi `RulePruner.sample` only `approxDist`
  changes; grammar size, pruning and coverage do not, and no GI or GrammarViz caller ranks
  parameters by `approxDist`.
- **Chunking positions on long series (SAX-12):** `ts2saxByChunking` computed each letter's
  position as `i * ts.length / paaSize` in `int` arithmetic, which overflows once `i *
  ts.length` passes 2^31 - 1 for some letter index `i`. For a series of 100,000 points and PAA
  size 30,000, 8,525 of the 30,000 positions came out negative (down to -71,582), with no
  error. The formula came in with 1.0.10 (af2087e, 2016-08-26; before it each letter's position
  was its index). The product is now computed in `long`. **Results change** only where it
  overflowed: the largest index is PAA size - 1, so positions change only where the series
  length times (PAA size - 1) exceeds 2^31 - 1; other inputs give the same positions.
- **HOT-SAX with a large discord count (SAXA2-2):** `HOTSAXImplementation.series2Discords`
  sized its visit registry as `windowSize * discordsNumToReport` in `int`. Asking for every
  discord overflowed: `k = Integer.MAX_VALUE` at w = 10 threw `IllegalArgumentException:
  Illegal initial capacity: -10`, and `k = 300,000,000` gave `-1294967296`. The product came
  with 0.9.0 (9cb8747, 2015-09-22), but up to 1.0.1 a count of 20 or more was replaced by 10;
  every release from 1.0.2 (a6be944, 2015-10-09, which removed that cap) to 2.0.3 throws. The
  registry's size hint is now at most the series length. On a 300-point random walk at w = 10,
  PAA 4, alphabet 4, both counts now return the 24 discords there are, as brute force does. A
  count of 0 or below is now rejected; see "A discord count below 1 is rejected" under Changed.
- **EMMA ran out of memory at larger PAA and alphabet sizes (SAXA2-1):** `series2EMMAMotifs`
  sized its bucket map as `(int) Math.pow(paaSize, alphabetSize)`. Each window adds at most one
  bucket, and the exponent was swapped besides (the number of words is `alphabetSize^paaSize`).
  At PAA 8 and alphabet 10 the hint was 8^10 = 1.07e9, so the map allocated a 2^30-slot table
  on the first word; at PAA 7 and alphabet 13, or PAA 4 and alphabet 20, the hint was capped at
  `Integer.MAX_VALUE` with the same table. On a 300-point series with `-Xmx2g`, PAA 4 and 6 with
  alphabet 10 returned and PAA 8 threw `OutOfMemoryError`, in 1.1.3, the first release with
  EMMA (the hint came with f38e10c, 2018-01-07), and in 2.0.3. The map is now sized from the
  number of windows (ruling of 2026-12-05). Results change only in ties between single
  matches, which the next entry settles.
- **EMMA breaks ties between single matches by the lowest position (ruling of 2026-12-06):**
  when no window has more than one match within the range, every candidate ties on the count
  and on the variance of its match distances (NaN for one distance, so the variance test never
  chose). EMMA kept the first candidate it met, and it meets equal-sized buckets in the hash
  map's iteration order, which depends on the map's capacity. A tie in count and variance now
  goes to the lowest position, so the motif is the lowest window that has a match, with that
  match, whatever the capacity. **Results change** where such a tie was settled otherwise.
  A comparison with master before these two changes ran 2,940 calls on valid input: the
  `SAXProcessor` conversions, approximation distances and shingles, `ParallelSAXImplementation`,
  HOT-SAX, brute-force discords and motifs, and EMMA, on four test series and six random walks
  at seven settings (PAA 3 to 8, alphabet 3 to 20), plus EMMA on 30 random walks at ten PAA and
  alphabet pairs, two windows and three ranges. Master ran with `-Xmx12g`, so that PAA 8 with
  alphabet 10 completed. All results were byte-identical except the `DiscordRecords` values
  changed on purpose (below) and 45 of the 1,940 EMMA calls. Those 45 are single-match ties:
  of the 93 EMMA results with one match, 48 were already the lowest window with a match and
  45 were a higher pair; all 93 now equal a brute-force search for the lowest window with a
  match. For example, on `ecg0606_1.csv` (first 600 points) with w = 120, PAA 4, alphabet 20
  and range 1.0, the motif was window 51 with its match at 199, and is now window 11 with
  456. 2.0.3 runs out of memory on that input with `-Xmx2g`, and with `-Xmx12g` gives window 51
  with 199. No EMMA result with two or more matches changed.
- **MINDIST tables are computed from the cuts (ruling of 2026-12-06):**
  `NormalAlphabet.getDistanceMatrix(a)` returned tables of 6-decimal literals, the same in every
  release from 0.1.0 to 2.0.3 (checked on seven Central jars; they date from the first commit
  with code, 83eee75). 1,084 of the 2,869 entries lay above the gap between the cuts they stand
  for, by up to 5.0e-7, so `SAXProcessor.saxMinDist` could exceed the distance it lower-bounds.
  At alphabet 4, the gap between letters `a` and `c` is the distance from the first cut to 0,
  0.67448975019608171, and the table gave 0.67449. The tables are now computed from the
  cuts when the class loads: 0 for equal or adjacent letters, otherwise
  `cuts[max(i, j) - 1] - cuts[min(i, j)]`. `scripts/NormalCuts.py --distances` prints the same
  values. jmotif-R's `sax_distance_matrix` holds the squares of the same expression, and on the
  same cuts the two tables agreed bit for bit in all 2,869 entries. **Results change:** 2,280 entries move, by up to 5.0e-7 (3.7e-6
  relative), at about the 6th significant digit: 1,196 up and 1,084 down; the 589 zeros stay.
  `saxMinDist` moves with them. EMMA skips a bucket whose MINDIST to the candidate exceeds the
  range, so the old tables could drop a true match whose distance lay just inside the range, by
  at most 5.0e-7 times the square root of the window length. For example, on a 20-point series
  of two piecewise-constant windows at w = 10, PAA 5, alphabet 15 and range 0.6941515674, the
  windows are 0.6941511348 apart and the old MINDIST was 0.694152: master before this change
  found no motif, and EMMA now finds window 0 with its match at 10. 2.0.3 runs out of memory on
  this input with `-Xmx2g` (its bucket map; see "EMMA ran out of memory" above), and with
  `-Xmx12g` it also finds no motif. No other method of the library uses the
  tables: SAX words, numerosity reduction, the discord searches and the approximation
  distances (which measure against the central lines) do not change.

### Changed
- **`TSProcessor.normOne` scales min to max (ruling of 2026-12-06):** it now returns
  `(x - min) / (max - min)`, so the minimum maps to 0 and the maximum to 1, as its Javadoc
  ("Normalizes data in interval 0-1") says. From 0.3.0 (2015; the first release on Maven Central
  with it is 0.3.3) to 2.0.3 it divided by the
  maximum: `{-1, 2}` gave `[-0.5, 1.0]` and now gives `[0, 1]`; `{3, 1, 5, 4}` gave
  `[0.6, 0.2, 1.0, 0.8]` and now gives `[0.5, 0, 1, 0.75]`. A constant series has no range
  and now gives zeros (a positive one gave ones): any value would be arbitrary, 0 avoids the
  NaN of 0 / 0, and `znorm` also maps a flat window to zeros. NaN values always stay NaN: when
  the other values have no range they give 0 (`{1, NaN, 1}` gives `[0, NaN, 0]`), an all-NaN
  series stays all NaN, and an empty one gives `[]`. **Results change for every series whose minimum is not 0.** No
  code in this library, GI, GrammarViz, sax-vsm or jmotif-conformance calls `normOne` (a search
  of their master branches), so only outside callers see the change.
- **The z-normalization threshold must be > 0:** every public method that takes the
  threshold now throws `IllegalArgumentException` when it is 0, negative or NaN, before
  doing any work; the message names the value (`normalization threshold must be finite and
  > 0, got 0.0`). The methods: `TSProcessor.znorm`; `SAXProcessor.ts2string`,
  `ts2saxByChunking`, `ts2saxViaWindow`, `ts2saxViaWindowGlobalZNorm`,
  `ts2saxViaWindowSkipping`, `approximationDistancePAA`, `approximationDistanceAlphabet`
  and `ts2Shingles`; both `HOTSAXImplementation.series2Discords`;
  `BruteForceDiscordImplementation.series2BruteForceDiscords`;
  `BruteForceMotifImplementation.series2BruteForceMotifs`;
  `EMMAImplementation.series2EMMAMotifs`; `ParallelSAXImplementation.process`; and the
  `SAXWorker` constructor. The new `TSProcessor.checkNormalizationThreshold` does the check.
  Every release accepted any threshold. At 0 or below, a window with SD 0 passed the
  threshold test and was divided by zero: its z-normalized values were NaN and its SAX word
  took the first letters, with no error or warning. On master before this change, a
  constant window (w = 20, PAA 4, alphabet 4, constant 1.0 or 7.7) gave `aaaa` at
  threshold 0 or -1 and `cccc` at 0.01. In 2.0.3 the constant 1.0 gave the same words; the
  constant 7.7 gave `aaaa` at every threshold, 0.01 included, because its SD came out NaN
  (SAX-2 above). A NaN threshold in 2.0.3 counted no window as flat, so the constant 1.0
  again gave NaN and `aaaa`; with the `!(sd >= threshold)` test of the SAX-2 fix it counted
  every window as flat, so every window became zeros (`cccc`). `+Infinity` is rejected
  too; see "The threshold must be finite" below.
  **Callers that pass 0, a negative value or NaN now get an exception;** pass a small
  positive value such as 0.01, the CLI default. Input the old version accepted is now
  rejected, so the next release is a minor version.
- **Command-line errors:** `SAXCLIConverter`, `TSBitmapPrinter` and `UCRdataBitmapPrinter`
  check `--threshold` before reading the data. A bad threshold, or another
  `IllegalArgumentException` from bad input, now prints one `Error:` line and the usage on
  stderr and exits with -10 (246 on Linux), without a stack trace. On master before this
  change `--threshold 0` ran and wrote output with exit 0 (flat windows got NaN and first
  letters). Two other `UCRdataBitmapPrinter` inputs that ended in a stack trace
  (exit 1) now give the `Error:` line too: `-p 0`, which failed in the heat map, and UCR
  data with a non-numeric value (`NumberFormatException`, `Error: For input string:
  "abc"`). For an option value that does not parse, see the next entry; for the inputs
  `SAXCLIConverter` now also checks, see "More command-line checks" below. For a window longer
  than the series or an unknown alphabet size in the bitmap printers, see "Command-line file
  errors" below.
- **Unknown options, `--help` and `-p 0` in the command-line tools:** `SAXCLIConverter`,
  `TSBitmapPrinter` and `UCRdataBitmapPrinter` put every argument they did not recognise into
  an unused list. A stray word has been ignored since the bitmap printers were added (0.3.0;
  the first release on Maven Central with them is 0.3.3) and since `SAXCLIConverter` took named
  options (0.5.0; before, it read positional arguments). An unknown option such as `--bogus 5`
  or `--threshold=0.5` (JCommander reads only `--threshold 0.5`) has been ignored since 1.2.0:
  up to 1.1.4 the tools used JCommander 1.48 or 1.58, which rejected it with a
  `ParameterException: Unknown option` stack trace and exit 1 (in 0.5.0 to 1.0.2
  `SAXCLIConverter` caught it, printed the stack trace and exited -1, 255 on Linux), and
  JCommander 1.78 (1.1.5, released on GitHub only, and 1.2.0) puts it in the list. An ignored
  argument let the tool run on its defaults and exit 0 when `-d` (and, for `SAXCLIConverter`,
  `-o`) was given; before 1.0.10 (8e5b94f) the bitmap printers had no default for `-o` and `-b`
  and needed them too. Otherwise the tool ended in a `NullPointerException`. No tool read
  `--help` or `-h`: `SAXCLIConverter` had no such option (up to 1.1.4 it was rejected as
  unknown), and the bitmap printers declared it but never read it. With a full command line the
  tool ignored it and ran; without `-d` (or `-o`, as above) it ended in the same
  `NullPointerException`. `TSBitmapPrinter -p 0` wrote its output from empty SAX words and
  exited 0; `UCRdataBitmapPrinter -p 0` wrote its output file and then failed in the heat map;
  `-p -1` threw `NegativeArraySizeException` in both. Now an unknown option or a stray argument
  prints `Error: unknown option: --bogus` (or `Error: unexpected argument: stray`) and the
  usage on stderr and exits -10 (246 on Linux); `-p` below 1 does the same with `Error: PAA
  size must be > 0, got 0`, before reading the data; both write nothing. An option value that
  does not parse, such as `-w abc`, also gives the `Error:` line now instead of a stack trace.
  `--help` and `-h` print the usage on stdout and exit 0, as running a tool with no arguments
  does. Valid command lines give the same output as before.
- **Input checks in the library (SAX-12):** `ts2saxViaWindowGlobalZNorm` and
  `ts2saxViaWindowSkipping` now throw `SAXException` for a window longer than the series, as
  `ts2saxViaWindow` has since 1.0.8; they returned no words. `TSProcessor.paa` throws
  `SAXException` (`PAA size must be > 0, got 0`) for a PAA size below 1; a size of 0 returned
  an empty array, so every SAX word was empty, and a negative size threw
  `NegativeArraySizeException`. `TSProcessor.ts2String` and `num2char(double, double[])`
  throw `IllegalArgumentException` (`at most 25 cuts (26 letters) are supported, got 30`) for
  26 or more cuts; a value above the 26th cut threw `ArrayIndexOutOfBoundsException`.
  `NormalAlphabet` gives at most 19 cuts, so only custom cuts reach that check. The
  behaviour replaced here is that of master before this change and of 2.0.3. **Callers that
  passed these inputs now get an exception** of a type the method already declares, or
  `IllegalArgumentException`.
- **More command-line checks (SAX-21):** `SAXCLIConverter` now requires `--data` and `--out`
  (the usage marks them `*`); without either it has ended in a `NullPointerException` stack
  trace since it took named options in 0.5.0 (exit 1; in 0.5.0 to 1.0.2, exit 255). It rejects
  `-p` below 1 and an alphabet size outside 2 to 20 before reading the data, and a window
  longer than the series right after reading it. On master before this change `-p 0` wrote
  empty words and exited 0, `-p -1` threw `NegativeArraySizeException` (exit 1), and the other
  two ended in a `SAXException` stack trace, exit -1 (255 on Linux). `TSBitmapPrinter` and
  `UCRdataBitmapPrinter` reject a shingle size below 1 or above the PAA size before reading the
  data. A shingle size of 0 or below ended in `StackOverflowError`; one above the PAA size (for
  example `-p 1` with the default `-s 2`) gave all-zero counts, and `TSBitmapPrinter` wrote
  them and exited 0 while `UCRdataBitmapPrinter` wrote them and then failed in the heat map.
  Each case now prints one `Error:` line and the usage on stderr, exits -10 (246 on Linux) and
  writes nothing. Valid command lines give the same output as before.
- **NaN values are imputed (ruling of 2026-12-05):** the `SAXProcessor` conversions, the
  discord and motif searches and `ParallelSAXImplementation.process` replace the NaN values of
  their input series by linear interpolation before any other work, with the new
  `TSProcessor.interpolateNaN`. A run of NaN between the valid values at `i0` and `i1` gets
  `x[i0] + (x[i1] - x[i0]) * (k - i0) / (i1 - i0)` at each `k`, evaluated in that order in
  double precision; NaN before the first valid value take that value, and NaN after the last
  valid value take that one. jmotif-R and saxpy use the same expression. The caller's array is
  not modified. Infinite values are rejected first (see "Infinite values in a series are
  rejected" below). A series of NaN only now throws
  `IllegalArgumentException` (`unable to impute NaN: all 20 values of the series are NaN`). The
  methods: `SAXProcessor.ts2string`, `ts2saxByChunking`, `ts2saxViaWindow`,
  `ts2saxViaWindowGlobalZNorm`, `ts2saxViaWindowSkipping`, `approximationDistancePAA`,
  `approximationDistanceAlphabet` and `ts2Shingles`; both `HOTSAXImplementation.series2Discords`;
  `BruteForceDiscordImplementation.series2BruteForceDiscords`;
  `BruteForceMotifImplementation.series2BruteForceMotifs`; `EMMAImplementation.series2EMMAMotifs`;
  and `ParallelSAXImplementation.process`, and through them the three command-line tools.
  `TSProcessor.znorm`, `paa` and the other `TSProcessor` helpers, and `SAXWorker`, do not
  impute: they take NaN as before (`znorm` of a window holding a NaN gives zeros, and `paa`
  gives NaN for a segment that holds one). Callers that use them directly must call
  `interpolateNaN` first. In 2.0.3 a window holding a NaN got the first letters, and so did every letter of a
  whole-series z-normalization (`ts2string`, `ts2saxByChunking`, `ts2saxViaWindowGlobalZNorm`);
  on master before this change such windows were zeros, the middle letters (SAX-2 above). For
  example, take `x[i] = i + 2 * Math.sin(i)` for i = 0 to 39 with `x[5] = NaN`, w = 10, PAA 4,
  alphabet 4 and no numerosity reduction. In 2.0.3 windows 0 to 5 gave `aaaa` and
  `ts2saxByChunking` with PAA 8 gave `aaaaaaaa`; on master they gave `cccc` and `cccccccc`. They
  now give `abcd`, `aacd`, `aadd`, `abdd`, `accd` and `abbd`, and `aaabcddd`. Window 6, which
  holds no NaN, gives `abbd` in all three. **Results change** for every series that holds a NaN. Series without NaN
  give the same results as before: 40 settings of 15 calls on five series, and 60 runs of the
  command-line tools, were byte-identical.
- **Discords below the tolerance are not reported (ruling of 2026-12-05):** brute force and
  HOT-SAX stop when the best remaining candidate has a nearest-neighbour distance below
  `DiscordRecords.DISCORD_TOLERANCE` (1e-9, strictly), return the discords found so far and log
  one INFO line (`stopping the discord search: the best remaining candidate, at 328, has the NN
  distance ..., below the tolerance 1.0E-9; 0 discords found`). Such a distance is the round-off
  of a repeating pattern. jmotif-R and saxpy use the same constant. In 2.0.3 and on master
  before this change both stopped only at a distance of exactly 0, without a log line above
  DEBUG: ten periods of `sin(2 pi i / 50)` with w = 50 gave three discords, at 328, 445 and 383
  with distances 3.0e-14, 2.9e-14 and 1.9e-14, and now give none. HOT-SAX now keeps the first
  candidate that has a neighbour even at distance 0, so that a series whose every distance is 0
  reaches the check (before, it found no candidate and returned nothing). **Results change**
  only where a reported discord had a distance below 1e-9; on 80 searches of valid input the
  positions, distances and distance-call counts are unchanged.
- **The threshold must be finite (ruling of 2026-12-05):** `+Infinity` is now rejected as 0 or
  a negative value is, by every method listed in "The z-normalization threshold must be > 0"
  above and by `--threshold` in the three command-line tools (exit -10, 246 on Linux). Every
  rejected value (0, a negative value, NaN, an infinity) gets one message,
  `normalization threshold must be finite and > 0, got Infinity`. jmotif-R rejects the same
  values, with its own wording (`'n_threshold' must be finite and > 0, got Inf`). The
  earlier text, `normalization threshold must be > 0, got ...`, came with the
  check in #46 (2ceac3c) after 2.0.3 and was never released: 2.0.3, the latest release,
  contains no threshold message and runs `--threshold 0` with exit 0. 2.0.3 accepted
  `+Infinity`: every window with a finite SD became zeros, the middle letters
  (`SAXCLIConverter --threshold Infinity` wrote `bbbb` words at alphabet 3). The usage text
  now says "finite and > 0".
- **Command lines (rulings of 2026-12-05):** `TSBitmapPrinter` and `UCRdataBitmapPrinter` now
  require `--data_in` (`-d`). Without it they print `Error: The following option is required:
  [--data_in | -d]` and the usage, and exit -10 (246 on Linux); in 2.0.3 and on master before
  this change they ended in a `NullPointerException` stack trace, exit 1. All three tools now
  take an argument that starts with `@` literally: JCommander no longer replaces `@file` by the
  arguments in that file. In 2.0.3 `SAXCLIConverter @args.txt` read its options from `args.txt`
  and converted; it now prints `Error: unexpected argument: @args.txt` and exits -10.
- **Infinite values in a series are rejected (ruling of 2026-12-05):** the methods listed in
  "NaN values are imputed" above, and `TSProcessor.interpolateNaN` itself, now throw
  `IllegalArgumentException` for a series that holds `+Infinity` or `-Infinity`, before
  imputing. The message names the first one and its 0-based index: `series must be finite, got
  Inf at index 20` (or `-Inf`). The new `TSProcessor.checkFinite` does the check. The three
  command-line tools print the message as one `Error:` line with the usage, exit -10 (246 on
  Linux) and write nothing. In `SAXCLIConverter` and `TSBitmapPrinter` the index counts the
  values read, so a line the reader skips (a value that does not parse, such as `inf`) is not
  counted. `UCRdataBitmapPrinter` reads each row as one series: the index counts within the
  row, the message does not name the row, and a value that does not parse ends the run with
  `Error: For input string: "inf"` (exit -10, 246 on Linux), as it did before. Releases accepted infinite
  values. For `x[i] = i + 2 * Math.sin(i)`, i = 0 to 39, with `x[20] = +Infinity`, w = 10,
  PAA 4, alphabet 4, the windows that hold it (11 to 20) gave `aaaa` in every release from
  0.1.0 to 2.0.3 and `cccc` (zeros) on
  master before this change; a NaN next to an infinity stayed NaN after
  imputation (`{Inf, NaN, 3}` gave `{Inf, NaN, 3}`). **Callers that pass infinite values now
  get an exception;** replace them first, for example with NaN, which is imputed.
- **An imputed value that overflows is rejected (ruling of 2026-12-06):** `interpolateNaN`, and
  through it every method that imputes, now throws the same `IllegalArgumentException` when a
  filled value comes out infinite, naming the filled position: `{Double.MAX_VALUE, NaN,
  -Double.MAX_VALUE}` gives `series must be finite, got -Inf at index 1`. The three
  command-line tools print the message as one `Error:` line and the usage, and exit -10 (246 on
  Linux). The fill follows the shared expression `x[i0] + (x[i1] - x[i0]) * (k - i0) / (i1 - i0)`,
  so it overflows when `x[i1] - x[i0]` does, or when its product with `k - i0` does: `{0, NaN,
  NaN, NaN, 1.5e308}` gives `got Inf at index 2`, although the exact value there is 7.5e307.
  Before, the infinity passed into the series after the finite check (`{MAX, NaN, -MAX}` gave
  `{MAX, -Infinity, -MAX}`), and its windows z-normalized to zeros. HOT-SAX alone already threw
  the same message, because its inner `ts2saxViaWindow` call checks the imputed series. Other
  inputs keep their bits: two seeded sets of imputation vectors (1,000 series each) hash as
  before.
- **Breakpoints are exact normal quantiles (rulings of 2026-12-05 and 2026-12-06):**
  `NormalAlphabet.getCuts(a)` now returns the correctly rounded quantiles `Phi^-1(k / a)`,
  k = 1 to a - 1: each cut is the double nearest the exact value, written as a
  17-significant-digit literal. `scripts/NormalCuts.py` computes them with mpmath at 60 digits
  (it used scipy's `norm.ppf`, which differs in 116 of the 190 values by up to 7 ulp), and
  `TestNormalAlphabetCuts` pins their bits; the master branches of jmotif-R and saxpy as of
  2026-12-06 (jmotif-R 33a7046, saxpy 5e78de4; not yet released) hard-code the same doubles. The
  cuts are symmetric: each negative cut is the exact negative of its mirror. Every release from
  0.1.0 to 2.0.3 has the same cuts: 7-digit values for alphabet sizes 3 and 4 (`±0.4307273`,
  `±0.6744898`, up to 5.0e-8 from the quantile) and 15 digits for sizes 5 to 20 (up to
  4.8e-15); 168 of the 190 values change. The MINDIST tables (`getDistanceMatrix`) now follow
  these cuts; see "MINDIST tables are computed from the cuts" under Fixed. **Results change** in
  rare windows: a letter changes where a PAA value lies between the old and the
  new cut. For example, on `300_signal1.txt` with w = 190, PAA 5 and alphabet 4, window 30635
  has a PAA value of 0.6744897630426008, above the new cut 0.67448975019608171 and below the
  old 0.6744898: `ts2saxViaWindow` gave `bcbcb` and now gives `bcbdb`. A search of 1.7 million
  windows (w 10 to 200, PAA 2 to 10, alphabets 3 to 20) over six series (`ecg0606_1.csv`,
  `TEK14.txt`, `TEK16.txt`, `TEK17.txt`, `asys40.txt`, `ann_gun_CentroidA1.csv`) and the first
  50,000 of the 536,976 points of `300_signal1.txt` found 3 such letters, all at alphabet 4 in
  that prefix of `300_signal1.txt`. The 60 command-line runs and the
  2,940 API calls of the comparison in the EMMA tie entry above gave the same words as before.
  Moving from scipy's values to the correctly rounded ones changed none of 1.47 billion letters
  (the five series `ecg0606_1.csv`, `TEK14.txt`, `ann_gun_CentroidA1.csv`, `asys40.txt` and the
  first 50,000 points of `300_signal1.txt`; w 10 to 200 in steps of 10, PAA 2 to 10, alphabets
  3 to 20, every window).
- **Central lines are exact normal quantiles (ruling of 2026-12-06):**
  `NormalAlphabet.getCentralCuts(a)`, which only `SAXProcessor.approximationDistanceAlphabet`
  uses, keeps its definition: for letter k = 1 to a, the quantile `Phi^-1((2k - 1) / (2a))`, the
  median of the letter's interval under the standard normal (not the mean over it, which lies
  further out, by up to 0.123 at the outer letters). Each line is now the double nearest the
  exact value, from `scripts/NormalCuts.py --centers` (mpmath, 60 digits), and
  `TestNormalAlphabetCentralCuts` pins their bits. Since 1.0.6 (2015) they were 15-digit
  literals, up to 4.83e-15 from the quantile: 186 of the 209 values change, the lines of sizes 5,
  6, 9, 11, 13, 18, 19 and 20 were not symmetric about 0, and the middle line of sizes 5 and 13
  was 2.8e-16 and of size 11 -1.4e-16; it is now exactly 0 for every odd size. **Approximation
  distances move in the last digits, by about 1e-15.** In 608 runs (eight series,
  `ecg0606_1.csv`, `TEK14.txt`, `ann_gun_CentroidA1.csv`, the first 800 points of
  `300_signal1.txt` and four seeded random walks; w/PAA 30/4, 50/5, 60/6 and 100/8; alphabets 2
  to 20), 532 values changed. In 2,280 runs on 15 UCR training sets and 15 random walks, 2,030
  changed, by up to 1.44e-15. The largest was on the first 1,200 values of the `Adiac_TRAIN`
  rows read in order (class labels dropped), at w 20, PAA 3 and alphabet 8: 0.2035163282134665
  on master before this change, 0.20351632821346505 now (2.0.3 gives 0.20351632821346655). GI's
  rule pruning calls this method, and GrammarViz's parameter sampler reaches it through GI.
- **`DiscordRecords.getMinDistance()` and `getTopHits(n)` (ruling of 2026-12-05):** the records
  are kept largest distance first, and `getMinDistance()` returned the first one's distance,
  the largest, while `getTopHits(n)` returned the last `n`, the `n` smallest. With distances
  1.0 (position 10), 5.0 (20) and 3.0 (30), `getMinDistance()` gave 5.0 and `getTopHits(1)`
  the record at 10, in every release from 0.1.0 to 2.0.3 (the code dates from the first commit
  with code, 83eee75, 2015-02-23). `getMinDistance()` now returns the smallest distance (1.0) and
  `getTopHits(n)` the `n` largest, largest first (`getTopHits(2)`: 20, then 30). A count at or
  above the size still returns every record. **Callers outside this library that use either
  method get different values;** no caller in GI, GrammarViz, sax-vsm or jmotif-conformance
  uses them. To keep the old values, take the distance of `get(0)` for the largest, or the
  last `n` records of the iteration for the `n` smallest.
- **A discord count below 1 is rejected (ruling of 2026-12-06):**
  `BruteForceDiscordImplementation.series2BruteForceDiscords` and both
  `HOTSAXImplementation.series2Discords` throw `IllegalArgumentException` (`number of discords
  must be > 0, got 0`) for a count of 0 or below, after the threshold check and before the
  series is checked. In 2.0.3 and on master before this change brute force returned no discords
  for such a count; HOT-SAX returned none for 0 and threw `IllegalArgumentException: Illegal
  initial capacity: -10` for -1 at w = 10 (its visit registry was sized as the window times the
  count). **Callers that pass 0 now get an exception** instead of an empty result.
- **Command-line file errors (ruling of 2026-12-06):** `SAXCLIConverter`, `TSBitmapPrinter`
  and `UCRdataBitmapPrinter` now check their files after the option checks and before they read
  or write anything: the input must exist, be a file and be readable, and `-o` and `-b` must be
  writable files or new files in a writable directory. A file that fails gives one line on
  stderr, without the usage, and exit -10 (246 on Linux), for example `Error: cannot read input
  file data.txt: no such file`, `Error: cannot read input file data.txt: permission denied` or
  `Error: cannot write output file /data/out/x.txt: no such directory /data/out`. Before, a
  missing input or an unwritable `-o` ended in a stack trace: exit 255 from the converter,
  after `error occured while parsing parameters [...]`, and exit 1 from the printers. An
  unwritable `-b` made the printers write the `-o` file and then fail; now neither file is
  written. `TSBitmapPrinter` draws a bitmap only for 16 or 64 shingles, so it checks `-b` only
  then, and a run with other counts still succeeds with any `-b`. An empty name gives `Error:
  cannot write output file: the name is empty`, and a path under a file `... is not a
  directory`. The same one-line error now covers a window longer than the series in the bitmap
  printers, which ended in a stack trace with exit 1. All three tools now check before reading
  the data that the window size is above 0 and not below the PAA size, and print the usage
  with the error: `Error: window size must be > 0, got 0` and `Error: PAA size must be between
  1 and the window size (3), got 6`. Before, both ended in `PAA size can't be greater than the
  timeseries size.` and a stack trace (exit 255 from the converter, 1 from the printers). The
  bitmap printers also check the alphabet size before reading the data, with the converter's
  message and the usage (`Error: alphabet size must be between 2 and 20, got 27`); before,
  0, 1 and 21 to 26 ended in a `SAXException` stack trace, 27 and above in
  `ArrayIndexOutOfBoundsException` and a negative size in `NegativeArraySizeException`, each
  with exit 1. When a bitmap will be drawn, the `-b` name must also have an
  extension `HeatChart.saveToFile` can write the chart in (png, gif, tiff or jpg, for example):
  `-b chart` gives `Error: cannot write bitmap file chart: the file name has no extension`, and
  `-b chart.xyz` or `-b chart.bmp` gives `... no image writer for the extension xyz` (bmp has no
  writer for an image with transparency). Before, a name without an extension failed after `-o`
  was written (stack trace, exit 1), and the other two wrote no bitmap and exited 0.
  `HeatChart.saveToFile` applies the same rule through the new `HeatChart.imageFormat(File)`,
  so it now throws `IOException` for those names; it returned normally and wrote nothing.
- **Discord searches check the window (ruling of 2026-12-06):**
  `BruteForceDiscordImplementation.series2BruteForceDiscords` and both
  `HOTSAXImplementation.series2Discords`, the library's only discord searches, throw
  `IllegalArgumentException` for a window below 1 or longer than the series (`window size must
  be between 1 and the series length (200), got 0`), after the threshold and discord-count
  checks and before the series is imputed. In 2.0.3, at n = 200: brute force returned no
  discord for w = 0 and w = 201, threw `RuntimeException` (`The location -1,200 out of bounds
  [0,199]`) for w = 202 and longer, and `IndexOutOfBoundsException` for w = -1; HOT-SAX
  threw `SAXException` for 0 (`PAA size can't be greater than the timeseries size.`) and 201
  (`Unable to saxify via window, window size is greater than the timeseries length...`), and
  `IllegalArgumentException: 0 > -1` for -1. On master before this change brute force threw
  `SAXException` for 201. **Callers that catch `SAXException` for a window below 1 or longer
  than the series** now get the unchecked `IllegalArgumentException` instead: brute force for a
  longer window, HOT-SAX for both. Windows from 1 to n give the same results as before.
- **The bitmap printers cap the number of shingles (ruling of 2026-12-06):** `TSBitmapPrinter` and
  `UCRdataBitmapPrinter` build every possible shingle, alphabet size ^ shingle size of them,
  before they read the data. They now refuse more than 16,777,216 (2^24) with the other option
  checks, before the files are checked, and print the usage: `Error: alphabet size ^ shingle size
  must be at most 16777216 (2^24), got 20^6`, exit -10 (246 on Linux). In 2.0.3 and on master
  before this change, `-a 20 -s 6` ran out of memory (`OutOfMemoryError: Java heap space`) in the
  default heap of a 31 GB machine (7.7 GB), and `-a 20 -s 10` failed at once with
  `OutOfMemoryError: Requested array size exceeds VM limit`, each with a stack trace and exit 1.
  At the limit `TSBitmapPrinter` (on a 300-point series) ran with `-Xmx4g` and ran out of memory
  with `-Xmx3g` at alphabet 2 and shingle 24, the longest shingles; 4^12, 8^8 and 16^6 ran with
  `-Xmx3g`. So `TSBitmapPrinter` needs about a 4 GB heap (`-Xmx4g`) for the largest accepted
  values; the default heap is a quarter of the memory the system reports. `UCRdataBitmapPrinter`
  builds the shingles again for each series and keeps one count per possible shingle for every
  series, so it needs more: at 16^6 it ran in the 7.7 GB default heap on the 16, 28 and 50 series
  of the `DiatomSizeReduction`, `Coffee` and `GunPoint` training sets (66 to 214 s, using the
  whole heap), and at 2^24 with shingle 24 on the 16 series (202 s); the 30 series of the
  repository's `CBF_TRAIN` at 16^6 ran out of memory with `-Xmx4g` and ran with `-Xmx8g` (109 s).
  A file with many series can need a larger `-Xmx` (ruling of 2026-12-06). The `-s` usage line
  states the limit, the 4 GB figure for `TSBitmapPrinter`, and that `UCRdataBitmapPrinter` can
  need more.
- **An empty UCR file is an error line (ruling of 2026-12-06):** `UCRdataBitmapPrinter` on a
  file with no series (empty, or blank lines only) prints `Error: cannot use input file
  data.txt: it has no series` without the usage, writes nothing, and exits -10 (246 on Linux),
  as the other file errors do. In 2.0.3 and on master before this change it ended in
  `NullPointerException: Cannot invoke "java.util.TreeSet.size()" because "shinglesSet" is
  null`, a stack trace and exit 1.

### Build
- **Version:** master is now `2.0.4-SNAPSHOT`. It carried the released version `2.0.3`
  after the release, so a `mvn install` from master put unreleased code into the local
  repository under the released coordinates (SAX-22).
- **No `simplelogger.properties` in the jar (SAX-23):** every jar since 1.0.7 (eb048bc,
  2016-03-09) shipped a configuration file for the slf4j-simple backend. Up to 1.1.4 that
  backend was a dependency; from 1.1.5 on the file mattered only to applications that use
  slf4j-simple themselves, where it could take the place of their own file on the classpath.
  Such applications now get their own settings, or slf4j-simple's defaults, which differ from
  the shipped file only in printing full logger names
  (`net.seninp.jmotif.sax.bitmap.TSBitmapPrinter` instead of `TSBitmapPrinter`). The tests
  use Logback and are unaffected.
- **Release javadoc runs doclint:** the `release` profile no longer sets `doclint` to `none`,
  so `mvn -Prelease javadoc:jar` reports doclint errors. It reports none at this version (58
  warnings, all for missing comments); with `HeatChart.java` as it was before the fix under
  Docs it reports the 5 errors, which `none` hid. `failOnError` is now `true` (it was
  `false`), so a doc error fails the release build: `mvn -Prelease -DskipTests javadoc:jar`
  succeeds at this version and fails with that `HeatChart.java`.
- **No benchmarks in the jar (ruling of 2026-12-06):** the package `net.seninp.jmotif.sax.tinker`
  (benchmarks and converters with `main` methods: `BenchmarkMotifDiscovery`,
  `DiscordDiscoveryPerformanceNew`, `MoviePrinter` and five more) moved from the library to the
  test sources. The jars from 0.9.0 (9cb8747) to 2.0.3 carried it (six checked on Central). No
  class of the library or its command-line tools uses it, nor do GI, GrammarViz, sax-vsm or jmotif-conformance. jfreechart,
  which only `MoviePrinter` used, is now a test dependency: the published POM lists it at test scope only
  (it was optional, so no project received it from this one), and the jar with dependencies
  (`-Psingle`) no longer bundles it, 218 entries instead of 1,008 (a 0.28 MB file instead of 1.95 MB).
- **jcommander is optional (ruling of 2026-12-06):** only the command-line tools
  (`SAXCLIConverter`, `TSBitmapPrinter`, `UCRdataBitmapPrinter` and their parameter classes) use
  it, so the published POM now marks it `<optional>`, as jfreechart was. **Projects that use
  this library as a dependency and run the command-line tools from it must declare
  `com.beust:jcommander` themselves;** without it the tools end in `NoClassDefFoundError`. GI,
  GrammarViz and sax-vsm already declare it. The library API does not need it, and the jar with
  dependencies (`-Psingle`) still bundles it.
- **The jar carries the license (ruling of 2026-12-06):** the license file is renamed from
  `LICENSE.txt` to `LICENSE`, and the build copies it into the jar as `META-INF/LICENSE`. The
  seven Central jars checked, 0.1.0 to 2.0.3, have no license file. The jar with dependencies
  keeps it beside slf4j-api's `META-INF/LICENSE.txt`; no other dependency ships a
  `META-INF/LICENSE`.

### Docs
- **`mvn javadoc:javadoc` passes:** it failed with 5 doclint errors in the vendored
  `util/HeatChart.java` (an `<h3>` after the class comment's implicit `<h1>`, and four `<tt>`
  tags, which HTML5 lacks). The headings now start at `<h2>` and `<tt>` is `<code>`. The release
  profile no longer turns doclint off; see "Release javadoc runs doclint" under Build.
- **`approximationDistancePAA` and `approximationDistanceAlphabet`** now say that a window below
  the threshold, or with a NaN standard deviation, is measured as zeros and still counts in the
  average: it adds 0 to the PAA distance, and for an even alphabet size it adds the central line
  of the letter that holds 0 to the alphabet distance (0.674 for size 2).
- **`@throws` of the `SAXProcessor` entry points:** `ts2string`, `ts2saxByChunking`,
  `ts2saxViaWindow`, `ts2saxViaWindowGlobalZNorm`, `ts2saxViaWindowSkipping`,
  `approximationDistancePAA`, `approximationDistanceAlphabet` and `ts2Shingles` now list the
  `IllegalArgumentException` for a series that holds an infinity or only NaN, as the discord
  and motif searches do; they listed only the threshold.

## [2.0.3] — 2026-12-03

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

## [2.0.0] — 2026-06-26

First release of the aligned 2.x line. See git tag `jmotif-sax-2.0.0` and the
[jmotif-conformance](https://github.com/jMotif/jmotif-conformance) golden tests for
behavioral details shared with saxpy and jmotif-R.

(This entry was dated 2026-06-30, the day the GitHub release page was created; the tag
and the Maven Central upload are dated 2026-06-26.)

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
