-- Adds the AI Engineer career direction and the skills that AI agent and LLM work asks for,
-- so the analytics can show how this area compares with the established roles.
-- Identifiers are fixed because the synthetic dataset in database/seed refers to them.

-- category: 1=DATA_AI
INSERT INTO job_roles (id, name, category) VALUES
    (11, 'AI Engineer', 1);

-- category: 2=DATABASE, 6=AI_ML
INSERT INTO skills (id, name, category) VALUES
    (41, 'LLM',                6),
    (42, 'LangChain',          6),
    (43, 'RAG',                6),
    (44, 'Prompt Engineering', 6),
    (45, 'AI Agents',          6),
    (46, 'Vector Database',    2);
