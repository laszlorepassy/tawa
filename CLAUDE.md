# Tawa – development rules

## Builds and tests: keep resource use low

The development machine has 13.8 GB of RAM; a Gradle build in WSL can take most of it.

- While working, run only the tests and compile tasks for the parts you changed.
- One build at a time: no parallel Gradle builds, and no parallel Docker or emulator runs unless strictly needed.
- Run the full relevant test suite once, at the end.
- In the report, list which test and build commands were run.
