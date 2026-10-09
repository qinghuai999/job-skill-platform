# Synthetic job dataset

Seed data for `job_db`: companies, job postings and the skills each posting requires.
The project does not scrape real job sites; this dataset is generated, and it is shaped on
purpose so that the analytics (popular roles, trending roles, popular skills, role
comparison) show clear and believable results.

| File | Purpose |
| --- | --- |
| `generate_seed.py` | Deterministic generator (Python 3 standard library only). All tunable parameters are in the table at the top. |
| `job_seed.sql` | The generated output, committed. Do not edit by hand. |
| `load_seed.sh` | Loads `job_seed.sql` into the local docker compose MySQL as `job_svc` and clears the dashboard cache. |

## What it contains

- **150 companies** with invented names and one of 17 industries. Any resemblance to a real
  company is a coincidence.
- **10,000 job postings**, ids 1 to 10,000, spread over the last 180 days (ids grow with the
  posting date). Each has a title that varies within its role (seniority prefix and common
  alternative titles), an Australian location or `Remote`, an employment type
  (about 70% full-time, 7% part-time, 18% contract, 5% casual), an annual AUD salary range
  that depends on role and seniority (8% advertise no salary: both columns `NULL`) and a
  short description.
- **49,056 skill links**: 3 to 7 distinct skills per posting, drawn with role-specific weights.

Job roles and skills are **not** in this file. They are reference data inserted by the
job-service migration `V2__insert_reference_data.sql`; the seed only refers to their ids.

## Designed trends

Growth is what the API calls `growthRate`: postings in the last 30 days compared with the
30 days before. Figures measured in MySQL after loading:

| Role | Postings | Share | Last 30 days | Previous 30 | Growth | Story | Top three skills |
| --- | ---: | ---: | ---: | ---: | ---: | --- | --- |
| Backend Developer | 1,520 | 15.2% | 255 | 253 | +0.8% | largest, steady | Java, Spring Boot, SQL |
| Software Engineer | 1,390 | 13.9% | 250 | 239 | +4.6% | slightly up | Java, Python, JavaScript |
| Data Engineer | 1,210 | 12.1% | 265 | 225 | +17.8% | clearly rising | Python, SQL, Spark |
| Frontend Developer | 1,090 | 10.9% | 166 | 175 | -5.1% | slow decline | JavaScript, TypeScript, React |
| DevOps Engineer | 1,010 | 10.1% | 203 | 184 | +10.3% | moderate growth | Kubernetes, Docker, CI/CD |
| Cloud Engineer | 920 | 9.2% | 193 | 169 | +14.2% | rising | AWS, Terraform, Azure |
| Data Scientist | 880 | 8.8% | 146 | 147 | -0.7% | flat | Python, Scikit-learn, SQL |
| Business Analyst | 790 | 7.9% | 112 | 124 | -9.7% | falling | SQL, Excel, Power BI |
| Machine Learning Engineer | 700 | 7.0% | 188 | 144 | +30.6% | fastest rising | Python, PyTorch, TensorFlow |
| Cybersecurity Engineer | 490 | 4.9% | 93 | 86 | +8.1% | rising | Linux, Python, Bash |

So "popular roles" is led by Backend Developer and "trending roles" by Machine Learning
Engineer. The ten most required skills overall are Python (4,487 postings), SQL (3,725),
AWS (3,590), Docker (2,815), Java (2,250), Kubernetes, CI/CD, Git, Linux and Azure.

The growth figures do not depend on luck: the number of postings of a role in each 30-day
period is computed from the role's `trend` parameters, and only the split over the days
inside a period is randomised.

## Regenerate

```bash
python3 database/seed/generate_seed.py
```

This rewrites `job_seed.sql` and prints the table above. The random seed is fixed, so
running it again without changing the script gives a byte-identical file. To change the
data, edit the parameters at the top of the script (volume, trend, skill weights, salary
band and titles per role), regenerate, and commit both files.

## Load

Requirements: the docker compose MySQL is running, and job-service has been started once so
that Flyway has created the tables and the reference data.

```bash
database/seed/load_seed.sh
```

The script works from any directory and takes about two seconds. It connects as `job_svc`,
the account that only has access to `job_db`, deletes the Redis keys
`dashboard:popular-roles`, `dashboard:trending-roles` and `dashboard:popular-skills`, and
prints the row counts.

Loading **replaces all companies and job postings**, including any created through the
admin pages. The file deletes the three tables' rows and inserts the dataset again in one
transaction, so it can be run as often as needed and a failed load changes nothing.
Ids are written explicitly, so job 4711 is the same posting after every load; favourites
and browsing history kept by interaction-service stay valid.

## Why the dates are relative

The analytics compare "the last 30 days" with "the 30 days before", counted back from
today in Brisbane, the application's business time zone. With fixed calendar dates the dataset would age: a month after it was
generated the current period would be empty and every trend would disappear. Each posting
therefore stores its date as an offset from the day it is loaded:

```sql
SET @today = DATE(UTC_TIMESTAMP() + INTERVAL 10 HOUR);
-- ...
DATE_SUB(@today, INTERVAL 17 DAY)
```

The offsets run from 0 (today) to 179. Brisbane is UTC+10 all year, so adding ten hours to
UTC gives the Brisbane date whatever time zone the MySQL server itself runs in. The data
still ages after loading, one day per day; run
`load_seed.sh` again before a demonstration to make the figures match the table above.
