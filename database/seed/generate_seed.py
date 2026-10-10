#!/usr/bin/env python3
"""Generate the synthetic job-posting dataset for the Job Skill Analysis Platform.

Usage:
    python3 generate_seed.py        # writes job_seed.sql next to this script

The output is deterministic: the same script always produces a byte-identical file
(fixed SEED, no timestamps, and every random decision is derived from random.random(),
the one generator method whose sequence Python guarantees across versions).

The data is shaped on purpose so the analytics have something to show:
  * every role has its own volume and its own trend over the 180 days,
  * every role has its own skill profile, salary band and title variants.
All of that is configured in section 1; section 2 onwards is the machinery.

The file only inserts companies, job postings and their skill links. Roles and skills are
reference data owned by the job-service migration V2__insert_reference_data.sql; the ids
used below must match that migration.
"""

from __future__ import annotations

import random
from dataclasses import dataclass, field
from pathlib import Path

# =============================================================================
# 1. Parameters
# =============================================================================

SEED = 3208                 # change this and every random decision changes with it
DAYS = 180                  # postings are spread over today-179 .. today
PERIOD = 30                 # analytics compare the last 30 days with the 30 days before
# The application decides "today" in Australia/Brisbane, which is UTC+10 all year (no daylight
# saving). The offset is applied to UTC in SQL, so the result does not depend on the time zone
# the MySQL server happens to run in.
BUSINESS_UTC_OFFSET_HOURS = 10
BATCH_ROWS = 500            # rows per multi-row INSERT statement
COMPANY_COUNT = 150
NULL_SALARY_SHARE = 0.08    # postings that do not advertise a salary (both columns NULL)
OUTPUT = Path(__file__).with_name("job_seed.sql")

# Skill ids, copied from the job-service migrations (V2 and V3).
SKILLS = {
    "Java": 1, "Python": 2, "JavaScript": 3, "TypeScript": 4, "SQL": 5, "Go": 6, "C#": 7,
    "HTML": 8, "CSS": 9, "Bash": 10, "Spring Boot": 11, "React": 12, "Node.js": 13,
    "Angular": 14, "Vue.js": 15, "Django": 16, ".NET": 17, "MySQL": 18, "PostgreSQL": 19,
    "MongoDB": 20, "Redis": 21, "AWS": 22, "GCP": 23, "Azure": 24, "Docker": 25,
    "Kubernetes": 26, "Terraform": 27, "CI/CD": 28, "Linux": 29, "Git": 30, "Spark": 31,
    "Kafka": 32, "Airflow": 33, "Tableau": 34, "Power BI": 35, "Excel": 36,
    "TensorFlow": 37, "PyTorch": 38, "Scikit-learn": 39, "NLP": 40,
    # Added by V3__add_ai_engineer_role_and_skills.sql.
    "LLM": 41, "LangChain": 42, "RAG": 43, "Prompt Engineering": 44, "AI Agents": 45,
    "Vector Database": 46,
}


@dataclass(frozen=True)
class Role:
    """Everything that makes one role's postings different from another's.

    id, name   Must match job_roles in the job-service migrations (V2 and V3).
    volume     Number of postings over the whole 180 days.
    trend      Relative posting rate at seven points in time: 180, 150, 120, 90, 60, 30 and
               0 days before the load date. The daily rate is interpolated linearly between
               them, so (trend[6] + trend[5]) / (trend[5] + trend[4]) - 1 is the growth the
               "trending roles" analytics will report (last 30 days vs the 30 before).
    salary     Annual AUD band of a mid-level posting; seniority scales it (see SENIORITY).
    titles     (advertised title, weight, skills that title always requires).
    skills     Skill name -> weight. A posting draws 3 to 7 distinct skills, one at a time,
               with probability proportional to the weights still in play. Each pick
               adjusts the remaining weights so that a posting stays coherent (see
               COMPANION_SKILLS, LANGUAGE_OF and ALTERNATIVE_SKILLS below).
    focus      What the work is about; used in the description text.
    industries Industry -> multiplier on how likely a company of that industry is to post
               this role (default 1).
    locations  Location -> multiplier on the base location weights (default 1).
    skill_counts  Weights for requiring 3, 4, 5, 6 or 7 skills (default SKILL_COUNTS).
    """

    id: int
    name: str
    volume: int
    trend: tuple
    salary: tuple
    titles: tuple
    skills: dict
    focus: tuple
    industries: dict = field(default_factory=dict)
    locations: dict = field(default_factory=dict)
    skill_counts: tuple = ()


ROLES = (
    # ---- Largest role, steady demand --------------------------------------------------
    Role(
        id=1, name="Backend Developer", volume=1450,
        #      -180  -150  -120   -90   -60   -30     0   days relative to the load date
        trend=(1.00, 1.01, 0.99, 1.00, 1.00, 1.00, 1.01),
        salary=(105_000, 135_000),
        titles=(
            ("Backend Developer", 30, ()),
            ("Backend Engineer", 20, ()),
            ("Java Developer", 16, ("Java",)),
            ("Backend Software Engineer", 12, ()),
            ("Java Backend Developer", 8, ("Java", "Spring Boot")),
            ("API Developer", 6, ()),
            (".NET Backend Developer", 5, ("C#", ".NET")),
            ("Python Backend Developer", 3, ("Python",)),
        ),
        skills={
            "Java": 12, "SQL": 8.5, "Spring Boot": 8, "Docker": 5, "AWS": 5, "MySQL": 4.5,
            "PostgreSQL": 4.5, "Redis": 3.5, "Git": 2, "Kafka": 2, "Kubernetes": 1.5,
            "CI/CD": 1.5, "C#": 1.5, "Python": 1.2, "Node.js": 1.2, "MongoDB": 1.2,
            ".NET": 1.2, "Go": 1, "Linux": 0.8, "Azure": 0.8, "Django": 0.5,
        },
        focus=("scalable REST APIs", "payment and billing services",
               "high-volume transaction systems", "core platform services"),
        industries={"Software": 1.8, "FinTech": 1.8, "Financial Services": 1.3},
    ),
    # ---- Slow decline ------------------------------------------------------------------
    Role(
        id=2, name="Frontend Developer", volume=1020,
        trend=(1.12, 1.10, 1.08, 1.06, 1.03, 0.98, 0.93),
        salary=(95_000, 125_000),
        titles=(
            ("Frontend Developer", 32, ()),
            ("Frontend Engineer", 18, ()),
            ("React Developer", 14, ("React",)),
            ("Front End Developer", 12, ()),
            ("UI Developer", 8, ()),
            ("Web Developer", 8, ()),
            ("Angular Developer", 4, ("Angular",)),
            ("Frontend Software Engineer", 4, ()),
        ),
        skills={
            "JavaScript": 12, "React": 9, "TypeScript": 8, "HTML": 4, "CSS": 4,
            "Angular": 2, "Vue.js": 2, "Node.js": 2, "Git": 1.5, "CI/CD": 0.8,
            "AWS": 0.6, "Docker": 0.4,
        },
        focus=("responsive web applications", "a shared component library",
               "customer-facing web experiences", "accessible user interfaces"),
        industries={"Software": 1.8, "Media & Entertainment": 1.8, "Retail & E-commerce": 1.5},
        locations={"Remote": 1.2},
    ),
    # ---- Clearly rising, accelerating over the last three months ----------------------
    Role(
        id=3, name="Data Engineer", volume=1140,
        trend=(0.80, 0.82, 0.85, 0.90, 1.00, 1.17, 1.39),
        salary=(115_000, 145_000),
        titles=(
            ("Data Engineer", 50, ()),
            ("Data Platform Engineer", 14, ()),
            ("Big Data Engineer", 12, ("Spark",)),
            ("ETL Developer", 8, ("SQL",)),
            ("Analytics Engineer", 8, ()),
            ("Data Pipeline Engineer", 8, ("Airflow",)),
        ),
        skills={
            "Python": 11, "SQL": 10, "Spark": 7, "AWS": 6, "Kafka": 5, "Airflow": 5,
            "Java": 2.5, "Azure": 2, "Docker": 2, "PostgreSQL": 2, "GCP": 1.5, "Git": 1,
            "Terraform": 1, "Kubernetes": 1, "Linux": 0.6, "MongoDB": 0.5, "Tableau": 0.5,
        },
        focus=("reliable data pipelines", "a cloud data platform",
               "real-time streaming data products", "data warehouse modernisation"),
        industries={"Data & Analytics": 3, "Financial Services": 1.5,
                    "Retail & E-commerce": 1.3, "Telecommunications": 1.3},
    ),
    # ---- Flat --------------------------------------------------------------------------
    Role(
        id=4, name="Data Scientist", volume=820,
        trend=(1.02, 1.00, 0.98, 1.01, 1.01, 1.00, 0.99),
        salary=(115_000, 150_000),
        titles=(
            ("Data Scientist", 60, ()),
            ("Applied Data Scientist", 12, ()),
            ("Data Scientist (NLP)", 8, ("NLP",)),
            ("Data Science Analyst", 8, ()),
            ("Research Data Scientist", 6, ()),
            ("Data Scientist (Machine Learning)", 6, ("Python", "Scikit-learn")),
        ),
        skills={
            "Python": 12, "SQL": 8, "Scikit-learn": 6.5, "TensorFlow": 3.5, "PyTorch": 3.5,
            "NLP": 3, "Tableau": 2.5, "Spark": 2, "AWS": 2, "Excel": 1.5, "Power BI": 1.5,
            "Git": 1, "Azure": 0.8, "GCP": 0.8, "Docker": 0.8,
        },
        focus=("predictive models", "customer analytics and forecasting",
               "experimentation and A/B testing", "recommendation models"),
        industries={"Data & Analytics": 3, "Financial Services": 1.5, "Insurance": 1.5,
                    "Healthcare": 1.4, "Retail & E-commerce": 1.3},
    ),
    # ---- Moderate, steady growth -------------------------------------------------------
    Role(
        id=5, name="DevOps Engineer", volume=950,
        trend=(0.75, 0.80, 0.85, 0.90, 0.96, 1.05, 1.16),
        salary=(120_000, 150_000),
        titles=(
            ("DevOps Engineer", 52, ()),
            ("Site Reliability Engineer", 16, ()),
            ("Platform Engineer", 14, ()),
            ("Build and Release Engineer", 6, ("CI/CD",)),
            ("DevOps Engineer (Kubernetes)", 6, ("Kubernetes",)),
            ("Infrastructure Automation Engineer", 6, ("Terraform",)),
        ),
        skills={
            "Docker": 9, "Kubernetes": 9, "CI/CD": 8, "AWS": 7, "Terraform": 7, "Linux": 6,
            "Bash": 5, "Python": 3, "Azure": 2.5, "Git": 1.5, "GCP": 1.5, "Go": 1,
        },
        focus=("automated delivery pipelines", "resilient production platforms",
               "infrastructure as code", "monitoring and incident response"),
        industries={"Cloud Services": 3, "Software": 1.6, "FinTech": 1.4,
                    "Telecommunications": 1.4},
        locations={"Remote": 1.4},
    ),
    # ---- Rising ------------------------------------------------------------------------
    Role(
        id=6, name="Cloud Engineer", volume=860,
        trend=(0.78, 0.80, 0.84, 0.90, 0.97, 1.10, 1.26),
        salary=(120_000, 155_000),
        titles=(
            ("Cloud Engineer", 44, ()),
            ("AWS Cloud Engineer", 16, ("AWS",)),
            ("Cloud Infrastructure Engineer", 12, ()),
            ("Azure Cloud Engineer", 10, ("Azure",)),
            ("Cloud Platform Engineer", 10, ()),
            ("Cloud Operations Engineer", 5, ()),
            ("GCP Cloud Engineer", 3, ("GCP",)),
        ),
        skills={
            "AWS": 13, "Azure": 8, "Terraform": 6.5, "GCP": 4, "Kubernetes": 3.5, "Docker": 3.5,
            "Linux": 3.5, "Python": 3, "CI/CD": 2.5, "Bash": 2.5, "Git": 1, "Go": 0.5,
        },
        focus=("secure cloud infrastructure", "cloud migration projects",
               "a multi-account cloud landing zone", "cost-efficient cloud platforms"),
        industries={"Cloud Services": 4, "Consulting": 1.6, "Telecommunications": 1.5,
                    "Financial Services": 1.3},
        locations={"Remote": 1.4},
    ),
    # ---- Second largest, generalist profile, slightly up -------------------------------
    Role(
        id=7, name="Software Engineer", volume=1320,
        trend=(0.90, 0.92, 0.94, 0.96, 0.98, 1.02, 1.07),
        salary=(105_000, 140_000),
        titles=(
            ("Software Engineer", 40, ()),
            ("Software Developer", 18, ()),
            ("Full Stack Developer", 16, ()),
            ("Full Stack Engineer", 8, ()),
            (".NET Developer", 7, ("C#", ".NET")),
            ("Application Developer", 6, ()),
            ("Software Engineer (Java)", 5, ("Java",)),
        ),
        skills={
            "Java": 8, "JavaScript": 5.5, "Python": 5.5, "SQL": 4.5, "Git": 3.5,
            "TypeScript": 3.5, "AWS": 3.5, "C#": 3, "React": 3, "Docker": 3, ".NET": 2.5,
            "Node.js": 2.5, "CI/CD": 2, "Spring Boot": 2, "PostgreSQL": 2, "Go": 1.5,
            "MySQL": 1.5, "Azure": 1.5, "Linux": 1.2, "Kubernetes": 1, "Angular": 1,
            "MongoDB": 1, "Django": 0.8, "Vue.js": 0.6,
        },
        focus=("new product features", "internal tools and services",
               "well-tested software across the stack", "customer-facing applications"),
        industries={"Software": 2, "Consulting": 1.3, "Media & Entertainment": 1.3},
    ),
    # ---- Smallest but one, fastest rising: quiet early on, then takes off --------------
    Role(
        id=8, name="Machine Learning Engineer", volume=620,
        trend=(0.55, 0.57, 0.62, 0.72, 0.90, 1.16, 1.52),
        salary=(130_000, 170_000),
        titles=(
            ("Machine Learning Engineer", 56, ()),
            ("ML Engineer", 22, ()),
            ("MLOps Engineer", 8, ("Docker",)),
            ("Deep Learning Engineer", 6, ("Python", "PyTorch")),
            ("NLP Engineer", 5, ("NLP",)),
            ("Applied ML Engineer", 3, ()),
        ),
        skills={
            "Python": 12, "PyTorch": 7, "TensorFlow": 6.5, "Scikit-learn": 4.5, "NLP": 4,
            "AWS": 4, "Docker": 3.5, "SQL": 2.5, "Kubernetes": 2, "GCP": 2, "Spark": 1.5,
            "Git": 1, "Azure": 1, "CI/CD": 1, "Airflow": 0.8, "Linux": 0.8,
            "LLM": 1.8, "RAG": 0.6,
        },
        focus=("production machine learning systems", "model training and serving pipelines",
               "large language model features", "computer vision models"),
        industries={"Data & Analytics": 3, "Software": 1.6, "Healthcare": 1.4,
                    "FinTech": 1.3},
        locations={"Remote": 1.4, "Sydney": 1.15},
    ),
    # ---- Smallest role, rising ---------------------------------------------------------
    Role(
        id=9, name="Cybersecurity Engineer", volume=480,
        trend=(0.85, 0.86, 0.90, 0.92, 0.96, 1.03, 1.12),
        salary=(118_000, 152_000),
        titles=(
            ("Cybersecurity Engineer", 34, ()),
            ("Security Engineer", 20, ()),
            ("Cyber Security Engineer", 16, ()),
            ("Cloud Security Engineer", 10, ("AWS",)),
            ("Security Operations Engineer", 8, ()),
            ("Application Security Engineer", 6, ()),
            ("DevSecOps Engineer", 6, ("CI/CD",)),
        ),
        skills={
            "Linux": 9, "Python": 7, "AWS": 6, "Bash": 6, "Azure": 5, "Docker": 2.5,
            "CI/CD": 2, "Kubernetes": 2, "Terraform": 2, "SQL": 2, "Git": 1.5, "GCP": 1.5,
            "Java": 1, "Go": 0.8,
        },
        focus=("threat detection and response", "secure-by-design platforms",
               "vulnerability management", "identity and access controls"),
        industries={"Cybersecurity": 6, "Financial Services": 2, "Insurance": 1.5,
                    "Telecommunications": 1.5, "Energy & Utilities": 1.4},
        locations={"Canberra": 2.5},
    ),
    # ---- Peaked about four months ago, falling since -----------------------------------
    Role(
        id=10, name="Business Analyst", volume=740,
        trend=(1.10, 1.15, 1.18, 1.15, 1.08, 0.97, 0.875),
        salary=(90_000, 120_000),
        titles=(
            ("Business Analyst", 54, ()),
            ("Technical Business Analyst", 14, ()),
            ("Business Intelligence Analyst", 10, ()),
            ("Business Systems Analyst", 8, ()),
            ("Business Data Analyst", 8, ("SQL",)),
            ("Digital Business Analyst", 6, ()),
        ),
        skills={
            "SQL": 10, "Excel": 9, "Power BI": 7, "Tableau": 5.5, "Python": 1.8,
            "MySQL": 0.8, "PostgreSQL": 0.8, "Azure": 0.8, "AWS": 0.6, "Git": 0.4,
        },
        focus=("requirements gathering and process improvement", "reporting and dashboards",
               "digital transformation projects", "stakeholder workshops and business cases"),
        industries={"Consulting": 3, "Financial Services": 2, "Insurance": 2,
                    "Energy & Utilities": 1.4, "Software": 0.6},
        locations={"Canberra": 1.6},
        # Analyst postings list fewer technical skills than engineering postings.
        skill_counts=(40, 35, 18, 5, 2),
    ),
    # ---- Newest role: barely advertised six months ago, now the fastest rising of all ---
    Role(
        id=11, name="AI Engineer", volume=600,
        trend=(0.30, 0.34, 0.42, 0.56, 0.80, 1.20, 1.90),
        salary=(135_000, 180_000),
        titles=(
            ("AI Engineer", 34, ()),
            ("AI Agent Engineer", 20, ("AI Agents", "LLM")),
            ("LLM Engineer", 14, ("LLM",)),
            ("Generative AI Engineer", 12, ("LLM",)),
            ("AI Agent Developer", 10, ("AI Agents",)),
            ("Applied AI Engineer", 6, ()),
            ("Prompt Engineer", 4, ("Prompt Engineering",)),
        ),
        skills={
            "Python": 12, "LLM": 9, "AI Agents": 7, "RAG": 6.5, "LangChain": 6,
            "Prompt Engineering": 5, "Vector Database": 4.5, "PyTorch": 3, "Docker": 3,
            "AWS": 3, "NLP": 2.5, "TypeScript": 2, "SQL": 2, "GCP": 1.8, "Azure": 1.8,
            "Kubernetes": 1.5, "PostgreSQL": 1.5, "Git": 1, "Redis": 1, "CI/CD": 0.8,
        },
        focus=("AI agents that plan tasks and call tools", "retrieval-augmented generation pipelines",
               "LLM-powered product features", "evaluation and guardrails for AI agents"),
        industries={"Software": 2, "Data & Analytics": 2, "FinTech": 1.3, "Consulting": 1.3},
        locations={"Remote": 1.6, "Sydney": 1.2},
    ),
)

# How many skills a posting requires: weights for 3, 4, 5, 6 and 7 skills.
SKILL_COUNTS = (10, 25, 32, 23, 10)

# Skills that belong together: once one of the pair is picked, the other one's weight is
# multiplied by the factor (only matters if the role lists that other skill at all).
COMPANION_SKILLS = {
    ("Java", "Spring Boot"): 2.5,
    ("C#", ".NET"): 8,
    ("Python", "Django"): 2,
    ("HTML", "CSS"): 2.5,
    ("AI Agents", "LLM"): 2.5,
    ("RAG", "Vector Database"): 3,
    ("LangChain", "LLM"): 2,
}

# Frameworks and libraries are never listed without their language: drawing one adds its
# language too (if only one slot is left, the language takes it).
LANGUAGE_OF = {
    "Spring Boot": "Java", ".NET": "C#", "Django": "Python",
    "TensorFlow": "Python", "PyTorch": "Python", "Scikit-learn": "Python",
    "LangChain": "Python",
}

# Alternatives a single posting rarely combines: once a skill from one team is picked, the
# weights of the skills in the other teams of the same group are multiplied by the factor.
ALTERNATIVE_SKILLS = (
    (0.15, (("Java", "Spring Boot"), ("C#", ".NET"), ("Django",))),   # back-end stacks
    (0.20, (("React",), ("Angular",), ("Vue.js",))),                  # front-end frameworks
    (0.40, (("AWS",), ("Azure",), ("GCP",))),                         # cloud providers
    (0.50, (("MySQL",), ("PostgreSQL",))),                            # relational databases
    (0.50, (("Tableau",), ("Power BI",))),                            # BI tools
    (0.70, (("TensorFlow",), ("PyTorch",))),                          # deep-learning libraries
)

# Seniority prefix, weight, multiplier applied to the role's salary band.
SENIORITY = (
    ("Graduate", 4, 0.62),
    ("Junior", 11, 0.75),
    ("", 45, 1.00),
    ("Senior", 28, 1.25),
    ("Lead", 8, 1.42),
    ("Principal", 4, 1.60),
)

# employment_type code (see V1__create_job_schema.sql), wording for descriptions, weight,
# seniority prefixes that are not offered on that basis.
EMPLOYMENT_TYPES = (
    (0, "full-time", 70, ()),
    (1, "part-time", 7, ("Lead", "Principal")),
    (2, "contract", 18, ("Graduate",)),
    (3, "casual", 5, ("Senior", "Lead", "Principal")),
)

# Location and base weight; a role's `locations` multipliers are applied on top.
LOCATIONS = (
    ("Sydney", 32), ("Melbourne", 27), ("Brisbane", 12), ("Perth", 8), ("Adelaide", 6),
    ("Canberra", 6), ("Remote", 9),
)

# Industry, number of companies, suffixes used to build the company names.
INDUSTRIES = (
    ("Software", 20, ("Software", "Labs", "Technologies", "Digital", "Systems")),
    ("Financial Services", 14, ("Bank", "Financial", "Capital", "Wealth", "Credit Union")),
    ("FinTech", 10, ("Pay", "Payments", "Ledger", "Fintech")),
    ("Consulting", 12, ("Consulting", "Advisory", "Partners", "Consulting Group")),
    ("Data & Analytics", 10, ("Analytics", "Data", "Insights", "Data Science")),
    ("Cloud Services", 9, ("Cloud", "Hosting", "Cloud Services", "Networks")),
    ("Cybersecurity", 8, ("Security", "Cyber", "Cyber Defence", "Secure")),
    ("Healthcare", 9, ("Health", "Medical", "Healthcare", "Diagnostics")),
    ("Retail & E-commerce", 9, ("Retail", "Marketplace", "Commerce", "Online")),
    ("Telecommunications", 6, ("Telecom", "Mobile", "Broadband")),
    ("Property & Construction", 5, ("Property", "Homes", "Construction")),
    ("Education", 6, ("Institute", "Learning", "Education", "Academy")),
    ("Energy & Utilities", 7, ("Energy", "Power", "Renewables", "Utilities")),
    ("Mining & Resources", 5, ("Mining", "Resources", "Minerals")),
    ("Logistics & Transport", 7, ("Logistics", "Freight", "Transport", "Couriers")),
    ("Media & Entertainment", 7, ("Media", "Studios", "Interactive", "Games")),
    ("Insurance", 6, ("Insurance", "Mutual", "Assurance")),
)

# First part of the invented company names. Each stem is used at most once, so names are
# unique. Two contain an apostrophe on purpose: the SQL escaping has to cope with it.
COMPANY_STEMS = (
    "Ironbark", "Redgum", "Bluegum", "Snowgum", "Ghost Gum", "Paperbark", "Stringybark",
    "Kurrajong", "Coolabah", "Mallee", "Mulga", "Saltbush", "Spinifex", "Boab", "Waratah",
    "Banksia", "Grevillea", "Boronia", "Bottlebrush", "Jacaranda", "Wattle Creek",
    "Lilly Pilly", "Tea Tree", "Lyrebird", "Kingfisher", "Kestrel", "Currawong", "Rosella",
    "Lorikeet", "Bluewren", "Firetail", "Honeyeater", "Brolga", "Pelican Point", "Heron Bay",
    "Osprey", "Cassowary", "Quokka", "Bilby", "Numbat", "Bandicoot", "Wallaroo", "Echidna",
    "Goanna", "Brumby", "Marlin", "Barramundi", "Sandstone", "Bluestone", "Red Earth",
    "Ochre", "Opal Coast", "Coral Bay", "Outer Reef", "Saltwater", "Tidewater", "Harbourline",
    "Headland", "Southerly", "Driftwood", "Breakwater", "Longshore", "Bushland", "Tableland",
    "Ridgeline", "Riverbend", "Creekside", "Stonebridge", "Clearwater", "Brightwater",
    "Silverline", "Goldfield", "Copperline", "Steelbridge", "Granite Peak", "Basalt",
    "Cobalt Bay", "Indigo", "Crimson Sky", "Amber Coast", "Southern Tide", "Southern Arc",
    "Tasman Arc", "Bass Coast", "Great Divide", "Northern Light", "Far Horizon",
    "Open Paddock", "Long Paddock", "Blue Mountain", "Snowy River", "Evening Star",
    "Morning Tide", "First Light", "Daybreak", "Trade Wind", "Sea Breeze", "Fairweather",
    "Truenorth", "Wayfinder", "Trailhead", "Signal Hill", "Beacon Hill", "Lantern",
    "Mainsail", "Windward", "Leeward", "Starboard", "Portside", "Anchorage", "Drover's Run",
    "Fisherman's Bend", "Stockyard", "Woolshed", "Homestead", "Dry Creek", "Black Swan",
    "White Ibis", "Wombat Hill", "Platypus Creek", "Dingo Ridge", "Taipan", "Wedgetail",
    "Sugar Glider", "Frogmouth", "Whipbird", "Bowerbird", "Spoonbill", "Sandpiper",
    "Shearwater", "Albatross", "Gannet", "Mangrove", "Samphire", "Kangaroo Paw",
    "Desert Pea", "Flame Tree", "Fig Tree", "She-Oak", "Blackwood", "Myrtle", "Sassafras",
    "Quandong", "Lemon Myrtle", "Wattleseed", "Finger Lime", "Macadamia", "Bunya", "Kauri",
    "Karri", "Jarrah", "Marri",
)

# Description = one opener + one skills sentence + one closer.
DESCRIPTION_OPENERS = (
    "{company} is hiring {a_title} {where}.",
    "{company} is looking for {a_title} {where}.",
    "Join {company} as {a_title} {where}.",
    "{company} has an opening for {a_title} {where}.",
)
DESCRIPTION_SKILLS = (
    "You will work on {focus} using {skills}.",
    "The role centres on {focus}, with hands-on use of {skills}.",
    "You will need solid experience with {skills} to deliver {focus}.",
    "Day to day you will use {skills} to support {focus}.",
)
DESCRIPTION_CLOSERS = (
    "This is a {employment} {role} role.",
    "This is a {employment} {role} position with flexible working arrangements.",
    "Apply now for this {employment} {role} role.",
    "The {role} position is offered on a {employment} basis.",
)


# =============================================================================
# 2. Random helpers (everything is built on rng.random() only, see module docstring)
# =============================================================================

def stream(index: int) -> random.Random:
    """An independent random stream, so tuning one aspect does not reshuffle the others."""
    return random.Random(SEED * 100 + index)


def pick(rng: random.Random, options, weights):
    """Return one option with probability proportional to its weight."""
    x = rng.random() * sum(weights)
    chosen = None
    for option, weight in zip(options, weights):
        if weight <= 0:
            continue
        chosen = option
        x -= weight
        if x < 0:
            break
    return chosen


def shuffle(rng: random.Random, items: list) -> None:
    """Fisher-Yates shuffle in place."""
    for i in range(len(items) - 1, 0, -1):
        j = int(rng.random() * (i + 1))
        items[i], items[j] = items[j], items[i]


def apportion(total: int, weights) -> list:
    """Split an integer total proportionally to the weights (largest-remainder method)."""
    scale = total / sum(weights)
    exact = [w * scale for w in weights]
    counts = [int(x) for x in exact]
    by_remainder = sorted(range(len(exact)), key=lambda i: (counts[i] - exact[i], i))
    for i in by_remainder[: total - sum(counts)]:
        counts[i] += 1
    return counts


# =============================================================================
# 3. Volume over time
# =============================================================================

def daily_rate(trend, days_ago: int) -> float:
    """Relative posting rate of a day, interpolated linearly between the trend points."""
    newest_first = trend[::-1]
    position = (days_ago + 0.5) / PERIOD          # middle of the day, in 30-day units
    index = int(position)
    fraction = position - index
    return newest_first[index] * (1 - fraction) + newest_first[index + 1] * fraction


def daily_counts(role: Role, rng: random.Random) -> list:
    """Number of postings of the role for each day; index = days before the load date.

    The total of every 30-day period follows the trend exactly (no randomness), which is
    what keeps the growth rates on target. Only the split of a period's postings over its
    30 days is jittered, so the daily series does not look machine-made.
    """
    rates = [daily_rate(role.trend, d) for d in range(DAYS)]
    periods = [range(start, start + PERIOD) for start in range(0, DAYS, PERIOD)]
    period_totals = apportion(role.volume, [sum(rates[d] for d in p) for p in periods])
    counts = []
    for period, total in zip(periods, period_totals):
        jittered = [rates[d] * (0.75 + 0.5 * rng.random()) for d in period]
        counts.extend(apportion(total, jittered))
    return counts


# =============================================================================
# 4. Companies
# =============================================================================

def build_companies(rng: random.Random) -> list:
    """Return [{'id', 'name', 'industry', 'size'}]; ids are 1..COMPANY_COUNT."""
    stems = list(COMPANY_STEMS)
    shuffle(rng, stems)
    companies = []
    for industry, count, suffixes in INDUSTRIES:
        for i in range(count):
            name = f"{stems.pop()} {suffixes[i % len(suffixes)]}"
            companies.append({"name": name, "industry": industry})
    shuffle(rng, companies)                       # ids are not grouped by industry
    for index, company in enumerate(companies):
        company["id"] = index + 1
    # A few large employers and a long tail of small ones.
    ranks = list(range(len(companies)))
    shuffle(rng, ranks)
    for company, rank in zip(companies, ranks):
        company["size"] = (rank + 4) ** -0.8
    return companies


# =============================================================================
# 5. Postings
# =============================================================================

def skill_links() -> dict:
    """Flatten COMPANION_SKILLS and ALTERNATIVE_SKILLS into {picked: {other: factor}}."""
    links = {name: {} for name in SKILLS}
    for (a, b), factor in COMPANION_SKILLS.items():
        links[a][b] = factor
        links[b][a] = factor
    for factor, teams in ALTERNATIVE_SKILLS:
        for team in teams:
            for other_team in teams:
                if other_team is not team:
                    for skill in team:
                        for other in other_team:
                            links[skill][other] = factor
    return links


SKILL_LINKS = skill_links()


def pick_skills(rng: random.Random, role: Role, required, count: int) -> list:
    """Draw `count` distinct skills: the title's required skills, then weighted picks.

    Returned with the title's skills first and the rest by descending role weight, so a
    description that names the first few names the most characteristic ones.
    """
    weights = dict(role.skills)
    chosen = []

    def take(skill):
        chosen.append(skill)
        weights.pop(skill, None)
        for other, factor in SKILL_LINKS[skill].items():
            if other in weights:
                weights[other] *= factor

    for skill in required:
        take(skill)
    while len(chosen) < count:
        skill = pick(rng, list(weights), list(weights.values()))
        language = LANGUAGE_OF.get(skill)
        if language and language not in chosen:
            take(language)
        if len(chosen) < count:
            take(skill)
    return sorted(chosen, key=lambda s: (s not in required, -role.skills.get(s, 0), SKILLS[s]))


def round_to(value: float, step: int) -> int:
    return int(value / step + 0.5) * step


def salary_range(rng: random.Random, role: Role, multiplier: float):
    """Return (salary_min, salary_max) in whole dollars, or None when not advertised."""
    if rng.random() < NULL_SALARY_SHARE:
        return None
    low, high = role.salary
    centre = (low + (high - low) * rng.random()) * multiplier
    spread = centre * (0.12 + 0.12 * rng.random())        # the range is 12-24% wide
    step = 5000 if rng.random() < 0.7 else 1000           # most adverts use round figures
    salary_min = round_to(centre - spread / 2, step)
    salary_max = max(round_to(centre + spread / 2, step), salary_min + step)
    return salary_min, salary_max


def with_article(title: str) -> str:
    """'a Backend Developer', 'an API Developer', 'an ML Engineer', 'a UI Developer'."""
    first_word = title.split()[0]
    vowel_sound = title[0] in "AEIO" or first_word in ("ML", "MLOps", "NLP")
    return ("an " if vowel_sound else "a ") + title


def join_names(names) -> str:
    """['Java', 'SQL', 'AWS'] -> 'Java, SQL and AWS'."""
    return ", ".join(names[:-1]) + " and " + names[-1]


def describe(rng: random.Random, posting: dict) -> str:
    role = posting["role"]
    location = posting["location"]
    values = {
        "company": posting["company"]["name"],
        "a_title": with_article(posting["title"]),
        "where": "working remotely" if location == "Remote" else f"based in {location}",
        "focus": pick(rng, role.focus, [1] * len(role.focus)),
        "skills": join_names(posting["skills"][: 3 + int(rng.random() * 2)]),
        "employment": posting["employment_label"],
        "role": role.name,
    }
    parts = (DESCRIPTION_OPENERS, DESCRIPTION_SKILLS, DESCRIPTION_CLOSERS)
    return " ".join(pick(rng, p, [1] * len(p)).format(**values) for p in parts)


def build_postings(companies: list) -> list:
    """Return the postings in id order (oldest first, so ids grow with the posted date)."""
    schedule_rng, field_rng, skill_rng, text_rng = stream(2), stream(3), stream(4), stream(5)

    # One slot per posting: (days before the load date, role).
    slots = []
    for role in ROLES:
        for days_ago, count in enumerate(daily_counts(role, schedule_rng)):
            slots.extend([(days_ago, role)] * count)
    shuffle(schedule_rng, slots)                  # mix the roles within a day ...
    slots.sort(key=lambda slot: -slot[0])         # ... and keep that mix (stable sort)

    company_weights = {
        role.id: [c["size"] * role.industries.get(c["industry"], 1) for c in companies]
        for role in ROLES
    }
    location_names = [name for name, _ in LOCATIONS]
    location_weights = {
        role.id: [weight * role.locations.get(name, 1) for name, weight in LOCATIONS]
        for role in ROLES
    }

    postings = []
    for index, (days_ago, role) in enumerate(slots):
        code, employment_label, _, excluded = pick(
            field_rng, EMPLOYMENT_TYPES, [e[2] for e in EMPLOYMENT_TYPES])
        prefix, _, multiplier = pick(
            field_rng, SENIORITY, [0 if s[0] in excluded else s[1] for s in SENIORITY])
        base_title, _, required = pick(field_rng, role.titles, [t[1] for t in role.titles])
        skill_count = 3 + pick(skill_rng, range(5), role.skill_counts or SKILL_COUNTS)
        posting = {
            "id": index + 1,
            "role": role,
            "days_ago": days_ago,
            "title": f"{prefix} {base_title}".strip(),
            "company": pick(field_rng, companies, company_weights[role.id]),
            "location": pick(field_rng, location_names, location_weights[role.id]),
            "salary": salary_range(field_rng, role, multiplier),
            "employment_type": code,
            "employment_label": employment_label,
            "skills": pick_skills(skill_rng, role, required, skill_count),
        }
        posting["description"] = describe(text_rng, posting)
        postings.append(posting)
    return postings


# =============================================================================
# 6. Validation: fail loudly instead of writing a file MySQL would reject
# =============================================================================

def check(condition, message: str) -> None:
    if not condition:
        raise SystemExit(f"generate_seed.py: invalid dataset: {message}")


def validate(companies: list, postings: list) -> None:
    # The parameter tables.
    for role in ROLES:
        check(len(role.trend) == DAYS // PERIOD + 1, f"{role.name}: trend needs 7 points")
        check(role.salary[0] < role.salary[1], f"{role.name}: salary band is empty")
        check(len(role.skills) >= 7, f"{role.name}: needs at least 7 skills to draw from")
        names = set(role.skills) | {s for _, _, required in role.titles for s in required}
        check(names <= set(SKILLS), f"{role.name}: unknown skills {sorted(names - set(SKILLS))}")
        for skill, language in LANGUAGE_OF.items():
            check(skill not in role.skills or language in role.skills,
                  f"{role.name}: lists {skill} but not {language}")

    # Companies: column lengths and the unique key (MySQL compares names case-insensitively).
    check(len(companies) == COMPANY_COUNT, "wrong number of companies")
    check(len({c["name"].casefold() for c in companies}) == len(companies),
          "duplicate company name")
    for c in companies:
        check(len(c["name"]) <= 200 and len(c["industry"]) <= 100, f"too long: {c['name']}")

    # Postings: column lengths, the link table's primary key, the salary rule.
    check(len(postings) == sum(role.volume for role in ROLES), "wrong number of postings")
    check({p["days_ago"] for p in postings} == set(range(DAYS)), "a day has no postings")
    for p in postings:
        where = f"posting {p['id']} ({p['title']}, {p['skills']})"
        check(len(p["title"]) <= 200 and len(p["location"]) <= 150, f"{where}: text too long")
        check(3 <= len(p["skills"]) <= 7, f"{where}: needs 3 to 7 skills")
        check(len(set(p["skills"])) == len(p["skills"]), f"{where}: duplicate skill")
        check(all(LANGUAGE_OF.get(s, s) in p["skills"] for s in p["skills"]),
              f"{where}: a framework without its language (add it to the title's skills)")
        check(p["salary"] is None or 0 < p["salary"][0] < p["salary"][1],
              f"{where}: salary_max must be above salary_min")
        check(p["role"].name in p["description"] and p["company"]["name"] in p["description"],
              f"{where}: description must mention the role and the company")

    # What the analytics need: a previous period to compare with, distinguishable roles.
    top_three = {}
    for role in ROLES:
        own = [p for p in postings if p["role"] is role]
        check(any(PERIOD <= p["days_ago"] < 2 * PERIOD for p in own),
              f"{role.name}: no postings in the previous 30-day period")
        top_three.setdefault(frozenset(n for n, _ in skill_ranking(own)[:3]), []).append(role.name)
    for names in top_three.values():
        check(len(names) == 1, f"{names} have the same top three skills")


# =============================================================================
# 7. SQL output
# =============================================================================

def sql_string(text: str) -> str:
    """Quote a string literal. Doubling the quote is valid in every sql_mode; backslashes
    and control characters are rejected because their meaning depends on the sql_mode."""
    if "\\" in text or not text.isprintable():
        raise ValueError(f"unsupported character in {text!r}")
    return "'" + text.replace("'", "''") + "'"


def insert_statements(table: str, columns: str, rows: list) -> list:
    """Multi-row INSERT statements of at most BATCH_ROWS rows each."""
    lines = []
    for start in range(0, len(rows), BATCH_ROWS):
        batch = rows[start:start + BATCH_ROWS]
        lines.append(f"INSERT INTO {table} ({columns}) VALUES")
        lines.extend(row + "," for row in batch[:-1])
        lines.append(batch[-1] + ";")
    return lines


def render_sql(companies: list, postings: list) -> str:
    company_rows = [
        f"({c['id']},{sql_string(c['name'])},{sql_string(c['industry'])})" for c in companies
    ]
    posting_rows = []
    link_rows = []
    for p in postings:
        salary = "NULL,NULL" if p["salary"] is None else f"{p['salary'][0]},{p['salary'][1]}"
        posting_rows.append(
            f"({p['id']},{p['role'].id},{sql_string(p['title'])},{p['company']['id']},"
            f"{sql_string(p['location'])},{salary},{p['employment_type']},"
            f"DATE_SUB(@today, INTERVAL {p['days_ago']} DAY),"
            f"{sql_string(p['description'])})"
        )
        link_rows.extend(f"({p['id']},{skill_id})"
                         for skill_id in sorted(SKILLS[name] for name in p["skills"]))

    lines = [
        "-- Synthetic dataset for job_db: companies, job postings and their skill links.",
        "-- GENERATED FILE, do not edit by hand. Change generate_seed.py and run it again:",
        "--     python3 generate_seed.py",
        f"-- Seed {SEED}: {len(company_rows)} companies, {len(posting_rows)} job postings, "
        f"{len(link_rows)} skill links.",
        "--",
        "-- Loading it REPLACES every company and job posting (see load_seed.sh). Job roles and",
        "-- skills are not touched: they come from the job-service Flyway migrations.",
        "-- posted_date is relative to the day the file is loaded (today-179 .. today, where",
        "-- today is the current date in Brisbane, the application's business time zone),",
        "-- so the 30-day analytics windows always contain data.",
        "",
        "SET NAMES utf8mb4;",
        "-- Today in Brisbane, computed once so that a load running across midnight cannot split",
        "-- the dates over two days.",
        f"SET @today = DATE(UTC_TIMESTAMP() + INTERVAL {BUSINESS_UTC_OFFSET_HOURS} HOUR);",
        "",
        "-- One transaction: if anything fails, the previous data stays in place.",
        "START TRANSACTION;",
        "",
        "-- Children first, so no foreign key is ever violated. Ids are explicit below and",
        "-- AUTO_INCREMENT counters are left alone.",
        "DELETE FROM job_posting_skills;",
        "DELETE FROM job_postings;",
        "DELETE FROM companies;",
        "",
    ]
    lines += insert_statements("companies", "id, name, industry", company_rows)
    lines.append("")
    lines += insert_statements(
        "job_postings",
        "id, role_id, title, company_id, location, salary_min, salary_max, employment_type,"
        " posted_date, description",
        posting_rows,
    )
    lines.append("")
    lines += insert_statements("job_posting_skills", "job_posting_id, skill_id", link_rows)
    lines += ["", "COMMIT;", ""]
    return "\n".join(lines)


# =============================================================================
# 8. Summary printed after generating (the same figures the analytics will show)
# =============================================================================

def print_summary(postings: list, size_bytes: int) -> None:
    total = len(postings)
    print(f"{OUTPUT.name}: {total} postings, {size_bytes / 1_000_000:.2f} MB")
    print(f"\n{'Role':<27}{'Total':>6}{'Share':>7}{'Last30':>8}{'Prev30':>8}{'Growth':>8}"
          f"{'AvgSalary':>11}  Top skills")
    for role in sorted(ROLES, key=lambda r: -r.volume):
        own = [p for p in postings if p["role"] is role]
        current = sum(1 for p in own if p["days_ago"] < PERIOD)
        previous = sum(1 for p in own if PERIOD <= p["days_ago"] < 2 * PERIOD)
        midpoints = [sum(p["salary"]) / 2 for p in own if p["salary"]]
        top = ", ".join(f"{name} {count * 100 // len(own)}%"
                        for name, count in skill_ranking(own)[:3])
        print(f"{role.name:<27}{len(own):>6}{len(own) / total:>7.1%}{current:>8}{previous:>8}"
              f"{current / previous - 1:>+8.1%}{sum(midpoints) / len(midpoints):>11,.0f}  {top}")
    print("\nTop 10 skills: " + ", ".join(
        f"{name} {count}" for name, count in skill_ranking(postings)[:10]))


def skill_ranking(postings: list) -> list:
    """[(skill name, number of postings requiring it)], most required first."""
    counts = dict.fromkeys(SKILLS, 0)
    for p in postings:
        for name in p["skills"]:
            counts[name] += 1
    return sorted(counts.items(), key=lambda item: (-item[1], SKILLS[item[0]]))


def main() -> None:
    companies = build_companies(stream(1))
    postings = build_postings(companies)
    validate(companies, postings)
    data = render_sql(companies, postings).encode("utf-8")
    OUTPUT.write_bytes(data)                      # bytes: no platform newline translation
    print_summary(postings, len(data))


if __name__ == "__main__":
    main()
