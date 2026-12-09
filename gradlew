#!/bin/sh
# Gradle wrapper wrapper - delegates to the system `gradle` command.
# In CI (GitHub Actions), `gradle` is provided by setup-java / setup-gradle.
exec gradle "$@"
