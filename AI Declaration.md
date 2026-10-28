# AI and Machine Translation Use Declaration

I used generative AI tools while completing this assignment. Each use is listed below with the
tool, the purpose, the prompts and where it was used. My prompts were written in Chinese; the
prompts below are English translations of the main ones. The full chat history can be provided
on request.

## What I did myself

- The idea of the platform, its main features, and its background and motivation.
- The system design: splitting the system into the User, Job and Interaction services, the
  microservice architecture, and the database table design.
- The choice of cloud platform and resources: GKE Autopilot in `australia-southeast1`, the number
  of replicas and the resources of each Pod.
- The product decisions made during development, for example using Brisbane time, a 7-day login,
  matching search keywords against skills instead of descriptions, and adding AI Engineer data.
- Typing the Dockerfiles and Kubernetes manifests into the project, running every build,
  deployment and test step on Google Cloud, finding the failures and checking each fix, and
  organising the commands into the notebook.
- The first draft of the proposal.
- Studying the AI-generated project by asking questions about its architecture, files and
  commands until I could explain each part myself.

## 1. Understanding the assignment

- **AI/MT Tool:** ChatGPT (OpenAI)
- **Purpose of Use:** To break the assignment down into tasks and steps, so that I understood what
  had to be done and in which order.
- **Prompts Used:** (summary) "Break down the INFS3208 individual project requirements and marking
  criteria into the tasks and steps I need to complete."
- **Where the AI/MT Tool Was Used:** Planning only. No text or code from this use is in the submission.

## 2. Turning my system design into a specification

- **AI/MT Tool:** ChatGPT (OpenAI)
- **Purpose of Use:** I gave ChatGPT my features, background, service split, microservice design
  and table design. ChatGPT turned them into a detailed specification that can be implemented step
  by step: the API list, the table definitions, the engineering rules and the development phases.
- **Prompts Used:** (summary) "Based on my ideas below (features, three microservices, database
  tables), write a specification that a developer can follow step by step."
- **Where the AI/MT Tool Was Used:** `docs/PROJECT_SPEC.md`.

## 3. Building the application

- **AI/MT Tool:** Claude Code (Anthropic, model Claude Opus 5.5)
- **Purpose of Use:** Claude reviewed the specification and built the application from it: the
  three Spring Boot services, the React frontend, the Flyway database migrations, the automated
  tests, the local development setup and the project documents. Claude also ran the local
  integration tests. Later changes were made by Claude at my request.
- **Prompts Used:**
  - "Read the V3 requirements and the project plan in this folder, check whether there are
    problems, and then decide how to split the work."
  - "Make the time consistent with Brisbane time, and change the login session expiry to 7 days."
  - "Add more AI-agent related data. Do not fuzzy-search descriptions; search skills instead.
    Update the related documents too."
- **Where the AI/MT Tool Was Used:** `user-service/`, `job-service/`, `interaction-service/`,
  `frontend/` (the application code and tests), `database/init/`, `docker-compose.yml`,
  `.env.example`, `docs/API_CONTRACT.md`, `docs/ENGINEERING_NOTES.md`, and `README.md`.

## 4. Synthetic dataset

- **AI/MT Tool:** Claude Code (Anthropic, model Claude Opus 5.5)
- **Purpose of Use:** To generate demonstration data that matches the project background and the
  table structure: about 10,000 job postings and 150 invented companies, with the skills of each
  posting and a designed trend for each role. The data is synthetic and only used for demonstration.
- **Prompts Used:** Part of the build instructions in section 3, and "Add more AI-agent related data."
- **Where the AI/MT Tool Was Used:** `database/seed/` (`generate_seed.py`, `job_seed.sql`,
  `load_seed.sh`) and the reference data in `job-service/src/main/resources/db/migration/`.

## 5. Proposal

- **AI/MT Tool:** Claude Code (Anthropic, model Claude Opus 5.5)
- **Purpose of Use:**
  - Cost estimation: Claude listed the cost of each resource from the official Google Cloud prices
    and estimated the monthly cost.
  - Architecture diagram: Claude drew the diagram from my description of the system.
  - Text: I wrote the first draft of the proposal in Chinese. Claude checked it against the project,
    pointed out mistakes, corrected and expanded it, translated the text into English (machine
    translation) and shortened it to fit the word limit.
- **Prompts Used:**
  - "Search the costs of the GKE Autopilot services and list them."
  - "Don't count the free tier; use the real price."
  - "Check whether my logic is correct, point out the problems, and then translate it into English."
  - "Make the shortened version following your plan."
- **Where the AI/MT Tool Was Used:** The proposal (Introduction, Technical Solutions including the
  cost table, and Architecture Design) and its architecture figure.

## 6. Containerisation and deployment on Google Cloud

- **AI/MT Tool:** Claude Code (Anthropic, model Claude Opus 5.5)
- **Purpose of Use:** Claude explained the deployment steps and gave me the content of the
  Dockerfiles, `nginx.conf` and the Kubernetes manifests with the meaning of each field, and the
  command for each step with an explanation of its parameters. I typed the files into the project,
  studied each command until I understood it, and ran every step myself: local image tests, Google
  Cloud setup, cluster creation, image push, deployment, data loading, scaling, Pod failure,
  rolling update, rollback and clean-up. When a step failed (typing mistakes in a Dockerfile, wrong
  probe ports, slow start-up of the Java services, a missing PATH entry), I sent the error to Claude,
  which helped me find the cause and correct the files. Claude also checked that the explanations
  in my notebook matched the commands.

  In the final test, I found two serious problems. Claude helped me find the causes and the fixes:

  1. **Old or blank page after an update.** After a rolling update, the browser often kept showing
     the old page, or a blank page, until I did a hard refresh. Nginx sent no cache rules, so the
     browser reused an old `index.html`, and a missing script file was answered with `index.html`.
     We changed `frontend/nginx.conf`, so `index.html` is always checked for a new version and a
     missing file returns 404.
  2. **502 errors while Pods were replaced.** During a rollout, a rollback or a Pod deletion, some
     requests failed with a 502 error. A Pod stopped at once, but the Google Cloud load balancer
     still sent requests to it for a few seconds. We added a `preStop` step to the four
     Deployments, so a stopping Pod keeps serving for 15 seconds before it shuts down.

- **Prompts Used:**
  - "From now on you must not do the steps yourself. Guide me and tell me how to do it: the
    Dockerfile and the k8s manifests, with detailed instructions."
  - "List all the other steps that are needed, so I can complete the notebook."
  - "Check whether the explanations and the code in my notebook match. Do not run anything, only
    read and check."
  - Screenshots of errors with questions such as "What is going on here?"
- **Where the AI/MT Tool Was Used:** `user-service/Dockerfile`, `job-service/Dockerfile`,
  `interaction-service/Dockerfile`, `frontend/Dockerfile`, `frontend/nginx.conf`, `k8s/`, and
  `deploy/Deployment_Commands.ipynb`.

## 7. Learning and understanding the architecture

- **AI/MT Tool:** Claude Code (Anthropic, model Claude Opus 5.5)
- **Purpose of Use:** Because a large part of the project was generated by AI, I used Claude as a
  tutor to study it in depth. I asked why each part of the architecture is designed the way it is,
  where the related data, configuration and files are, and what each of them is used for. I asked
  follow-up questions until I could explain each part in my own words.
- **Prompts Used:** (examples)
  - "I still don't understand the part about the monolithic application. Explain it with an example."
  - "What does 'the four components are packaged with Docker, stored in Artifact Registry and deployed
    on the GKE Autopilot cluster' mean?"
  - "After I change the business code, what is the process? Do I rebuild the image and upload it to
    Artifact Registry myself?"
  - "Where is the image stored after it is built?"
  - "Why is no CPU or storage specified when the cluster is created? Where are the connection and
    configuration saved on my computer?"
  - "So MySQL and the three application Pods can be on one node?"
  - "Why do the two application services start much more slowly?" and "Is 0.25 CPU enough?"
  - "What is this command doing?" (about `kubectl get endpoints`)
  - "How do I check the deployment in the console? I uploaded the Secret and the database script;
    how do I verify them?"
- **Where the AI/MT Tool Was Used:** For my own understanding. It is not a separate part of the
  submission, but it is the basis of how I explain the architecture, the deployment and the
  notebook in the presentation.

## 8. Reading the assignment documents (machine translation)

- **AI/MT Tool:** Claude Code (Anthropic, model Claude Opus 5.5)
- **Purpose of Use:** To translate the assignment specification and the marking criteria into
  Chinese, so I could read them carefully.
- **Prompts Used:** "Translate the whole assignment document for me." "Translate the marking
  criteria in full as well."
- **Where the AI/MT Tool Was Used:** For my own understanding only. No translated text is in the
  submission.

## 9. This declaration

- **AI/MT Tool:** Claude Code (Anthropic, model Claude Opus 5.5)
- **Purpose of Use:** I wrote the outline of this declaration in Chinese. Claude wrote it in English
  from my outline and the history of the project.
- **Prompts Used:** "Write the AI declaration into the README in English, following the required
  format, based on my outline and the details of how we built the project."
- **Where the AI/MT Tool Was Used:** This file, `AI Declaration.md`.
