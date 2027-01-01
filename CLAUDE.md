# Tawa – development rules

## Builds and tests: keep resource use low

The development machine has 13.8 GB of RAM. The app is in `web-ts`; `npm run check`, `npm test` and `npm run build` are run there.

- While working, run only the tests for the parts you changed.
- One build at a time.
- Run the full test suite once, at the end.
- In the report, list which test and build commands were run.

## Agents: use Haiku where it lowers the cost

- Standard way of working here: hand the subtasks of a change to Haiku subagents, and write a test for everything that can be tested (a bug fix gets a test that would have caught it). Review what the agents changed before reporting it.
- Start Haiku subagents (`model: "haiku"`) whenever delegating makes the task cheaper: self-contained mechanical work with much to read and a short answer, such as scanning long build or test logs, broad searches or routine checks of a published site.
- When a few direct tool calls are cheaper than briefing an agent, do it directly. Builds still run one at a time.

## Git: no co-author lines

- Never add `Co-Authored-By` (or any other co-author / attribution trailer) to commit messages or pull request descriptions in this repository. Commit messages end with the subject and body only.

## todo.md 

Ha a feladatok elkészültek és az új változat kiadásra került, a kész tételek a `docs/todo-archive/ÉÉÉÉ-HH-NN.md` fájlba kerülnek (a kiadás dátumával), itt pedig csak a hivatkozás és a nyitott tételek maradnak.
