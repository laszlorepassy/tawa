# Tawa – development rules

## Builds and tests: keep resource use low

The development machine has 13.8 GB of RAM; a Gradle build in WSL can take most of it.

- While working, run only the tests and compile tasks for the parts you changed.
- One build at a time: no parallel Gradle builds, and no parallel Docker or emulator runs unless strictly needed.
- Run the full relevant test suite once, at the end.
- In the report, list which test and build commands were run.

## Agents: use Haiku where it lowers the cost

- Start Haiku subagents (`model: "haiku"`) whenever delegating makes the task cheaper: self-contained mechanical work with much to read and a short answer, such as scanning long build or test logs, broad searches or routine checks of a published site.
- When a few direct tool calls are cheaper than briefing an agent, do it directly. Builds still run one at a time.

## Git: no co-author lines

- Never add `Co-Authored-By` (or any other co-author / attribution trailer) to commit messages or pull request descriptions in this repository. Commit messages end with the subject and body only.

## todo.md 

Ha a feladatok elkészültek és az új változat kiadásra került, a kész tételek a `docs/todo-archive/ÉÉÉÉ-HH-NN.md` fájlba kerülnek (a kiadás dátumával), itt pedig csak a hivatkozás és a nyitott tételek maradnak.
