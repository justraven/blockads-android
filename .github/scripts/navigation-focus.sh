#!/usr/bin/env bash
set -eu
cls=app.pwhs.blockads.ui.NavigationSmokeTest
result=0
for attempt in isolated-1 isolated-2 isolated-3 class; do
  filter="$cls#backFromANonHomeTabRootGoesHome"
  if [[ $attempt == class ]]; then filter="$cls"; fi
  ./gradlew -Ptunnel.source=prebuilt "-Pandroid.testInstrumentationRunnerArguments.class=$filter" :app:connectedFdroidDebugAndroidTest --rerun || result=1
  mkdir -p "navigation-focus-reports/$attempt"
  cp -r app/build/outputs/androidTest-results/connected/. "navigation-focus-reports/$attempt/" || exit 1
done
exit "$result"
