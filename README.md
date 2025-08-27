# PunchLogicTest

Reads `PunchLogicTest.jsonc` and prints one line per employee with:
- **Regular Hours** (first 40)
- **Overtime Hours** (40–48, wage ×1.5)
- **Double-time Hours** (>48, wage ×2.0)
- **Wage Total** (multipliers on wages only)
- **Benefits Total** (benefit rate × all hours; no multipliers)

## Input
`PunchLogicTest.jsonc` (JSON with comments allowed) containing:
- `jobMeta`: each job’s `job`, `rate`, `benefitsRate`
- `employeeData`: each employee’s `employee` and list of `timePunch` (`job`, `start`, `end`)

Place the file in the project root (same folder as `pom.xml`).

## How it calculates
1. Sort each employee’s punches by time.
2. Track total hours across **all jobs**.
3. Split hours into bands in order: **REG → OT → DT**.
4. Wages use multipliers; benefits pay flat per hour.

## Run
```bash
mvn -q -DskipTests package
mvn -q exec:java          # uses ./PunchLogicTest.jsonc by default
