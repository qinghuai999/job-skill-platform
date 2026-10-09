-- Reference data the application cannot work without: the admin job form and the role
-- comparison page both select from these lists. Identifiers are fixed because the synthetic
-- dataset in database/seed refers to them.

-- category: 0=SOFTWARE_DEVELOPMENT, 1=DATA_AI, 2=CLOUD_INFRASTRUCTURE, 3=CYBER_SECURITY, 4=BUSINESS_ANALYSIS
INSERT INTO job_roles (id, name, category) VALUES
    (1,  'Backend Developer',         0),
    (2,  'Frontend Developer',        0),
    (3,  'Data Engineer',             1),
    (4,  'Data Scientist',            1),
    (5,  'DevOps Engineer',           2),
    (6,  'Cloud Engineer',            2),
    (7,  'Software Engineer',         0),
    (8,  'Machine Learning Engineer', 1),
    (9,  'Cybersecurity Engineer',    3),
    (10, 'Business Analyst',          4);

-- category: 0=PROGRAMMING_LANGUAGE, 1=FRAMEWORK, 2=DATABASE, 3=CLOUD, 4=DEVOPS, 5=DATA, 6=AI_ML
INSERT INTO skills (id, name, category) VALUES
    (1,  'Java',         0),
    (2,  'Python',       0),
    (3,  'JavaScript',   0),
    (4,  'TypeScript',   0),
    (5,  'SQL',          0),
    (6,  'Go',           0),
    (7,  'C#',           0),
    (8,  'HTML',         0),
    (9,  'CSS',          0),
    (10, 'Bash',         0),
    (11, 'Spring Boot',  1),
    (12, 'React',        1),
    (13, 'Node.js',      1),
    (14, 'Angular',      1),
    (15, 'Vue.js',       1),
    (16, 'Django',       1),
    (17, '.NET',         1),
    (18, 'MySQL',        2),
    (19, 'PostgreSQL',   2),
    (20, 'MongoDB',      2),
    (21, 'Redis',        2),
    (22, 'AWS',          3),
    (23, 'GCP',          3),
    (24, 'Azure',        3),
    (25, 'Docker',       4),
    (26, 'Kubernetes',   4),
    (27, 'Terraform',    4),
    (28, 'CI/CD',        4),
    (29, 'Linux',        4),
    (30, 'Git',          4),
    (31, 'Spark',        5),
    (32, 'Kafka',        5),
    (33, 'Airflow',      5),
    (34, 'Tableau',      5),
    (35, 'Power BI',     5),
    (36, 'Excel',        5),
    (37, 'TensorFlow',   6),
    (38, 'PyTorch',      6),
    (39, 'Scikit-learn', 6),
    (40, 'NLP',          6);
