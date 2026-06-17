# aidlc-gates

Run the spring-petclinic-rest AIDLC quality gates and report a pass/fail table. Stop and report on the first failure.

Working directory: `/Users/jayachandranmurugesh/myprojects/spring-petclinic-rest`

Steps (in order):

1. **Build + all gates** — `./mvnw verify`
   This runs Checkstyle, SpotBugs, the full test suite, and JaCoCo in one pass.

2. **Test totals** — aggregate from `target/surefire-reports/*.txt`:
   `grep -hE "Tests run:" target/surefire-reports/*.txt | awk -F'[:,]' '{t+=$2;f+=$4;e+=$6;s+=$8} END{printf "Tests run: %d, Failures: %d, Errors: %d, Skipped: %d\n",t,f,e,s}'`

3. **Coverage** — parse `target/site/jacoco/jacoco.xml` (XML, not csv). Read the final
   INSTRUCTION/BRANCH/LINE `<counter>` elements (project totals are the last ones in the file).

4. **Report** this table:

   | Gate | Status | Notes |
   |---|---|---|
   | Checkstyle | ✅/❌ | violations |
   | SpotBugs | ✅/❌ | bugs |
   | Tests | ✅/❌ | run / failures / skipped |
   | Coverage | ✅/❌ | instruction %, branch % |

Report only measured numbers. If `verify` fails, show the failing plugin/test output and stop.
