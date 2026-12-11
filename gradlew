#!/bin/bash
export ANDROID_HOME=/opt/android-sdk
exec /opt/gradle-8.4/bin/gradle "$@"
