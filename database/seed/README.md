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
- **49,081 skill links**: 3 to 7 distinct skills per posting, drawn with role-specific weights.

Job roles and skills are **not** in this file. They are reference data inserted by the
job-service migrations (`V2__insert_reference_data.sql` and
`V3__add_ai_engineer_role_and_skills.sql`); the seed only refers to their ids.

## Designed trends

Growth is what the API calls `growthRate`: postings in the last 30 days compared with the
30 days before. Figures measured in MySQL after loading:

| Role | Postings | Share | Last 30 days | Previous 30 | Growth | Story | Top three skills |
| --- | ---: | ---: | ---: | ---: | ---: | --- | --- |
| Backend Developer | 1,450 | 14.5% | 243 | 242 | +0.4% | largest, steady | Java, Spring Boot, SQL |
| Software Engineer | 1,320 | 13.2% | 238 | 227 | +4.8% | slightly up | Java, Python, JavaScript |
| Data Engineer | 1,140 | 11.4% | 250 | 212 | +17.9% | clearly rising | SQL, Python, Spark |
| Frontend Developer | 1,020 | 10.2% | 155 | 163 | -4.9% | slow decline | JavaScript, TypeScript, React |
| DevOps Engineer | 950 | 9.5% | 190 | 173 | +9.8% | moderate growth | Kubernetes, CI/CD, Docker |
| Cloud Engineer | 860 | 8.6% | 180 | 158 | +13.9% | rising | AWS, Terraform, Azure |
| Data Scientist | 820 | 8.2% | 136 | 137 | -0.7% | flat | Python, SQL, Scikit-learn |
| Business Analyst | 740 | 7.4% | 105 | 116 | -9.5% | falling | SQL, Excel, Power BI |
| Machine Learning Engineer | 620 | 6.2% | 166 | 128 | +29.7% | rising fast | Python, PyTorch, TensorFlow |
| AI Engineer | 600 | 6.0% | 210 | 136 | +54.4% | newest, fastest rising | Python, LLM, AI Agents |
| Cybersecurity Engineer | 480 | 4.8% | 91 | 84 | +8.3% | rising | Python, Linux, Bash |

So "popular roles" is led by Backend Developer and "trending roles" by AI Engineer, a role
that was barely advertised six months ago. The ten most required skills overall are Python
(4,727 postings), SQL (3,534), AWS (3,420), Docker (2,799), Java (2,189), Kubernetes, CI/CD,
Linux, Azure and Git. The dashboard lists the top 10 roles, so with 11 roles the smallest
(Cybersecurity Engineer) is not in "popular roles" and the one with the lowest growth
(Business Analyst) is not in "trending roles".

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
