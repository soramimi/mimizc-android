# GNU Make 4.3+ (grouped targets). See docs/arch-linux.md.
SHELL := /bin/bash
.SHELLFLAGS := -eu -o pipefail -c
.DEFAULT_GOAL := debug
# Native staging replaces directories also read by Gradle.
.NOTPARALLEL:

ifneq ($(wildcard /usr/lib/jvm/java-21-openjdk/bin/javac),)
export JAVA_HOME ?= /usr/lib/jvm/java-21-openjdk
endif
export ANDROID_HOME ?= $(or $(ANDROID_SDK_ROOT),$(HOME)/Android/Sdk)
NDK_VERSION := 29.0.14206865
# Arch's android-ndk package exports a system-wide NDK, possibly an older release.
ifneq ($(shell awk '/^Pkg.Revision/ {print $$3}' "$(ANDROID_NDK_HOME)/source.properties" 2>/dev/null),$(NDK_VERSION))
ANDROID_NDK_HOME := $(ANDROID_HOME)/ndk/$(NDK_VERSION)
endif
export ANDROID_NDK_HOME
export ANDROID_NDK_ROOT := $(ANDROID_NDK_HOME)
export ANDROID_NDK := $(ANDROID_NDK_HOME)

LOCAL_MANAGER := tools/cmdline-tools/bin/sdkmanager
SDKMANAGER ?= $(shell if test -x "$(ANDROID_HOME)/cmdline-tools/latest/bin/sdkmanager"; then \
    echo "$(ANDROID_HOME)/cmdline-tools/latest/bin/sdkmanager"; else command -v sdkmanager || echo $(LOCAL_MANAGER); fi)
GRADLE_FLAGS ?= --no-configuration-cache
GRADLE := ./gradlew $(GRADLE_FLAGS)

# Linux x86-64 binary matching Mozc's .bazeliskrc.
BAZEL_VERSION := 9.0.2
BAZEL_SHA256 := 422e7a1690b76d7e615c29091d3aca28d0bd3a93fe3c93cbefb8f72d774926d5
BAZEL_FILE := tools/bazel-$(BAZEL_VERSION)-linux-x86_64
export BAZEL ?= $(CURDIR)/$(BAZEL_FILE)

DICTS := $(addprefix third_party/dictionaries/,dic-nico-intersection-pixiv.txt katakana-english.txt jawiki.txt)
ABIS := arm64-v8a armeabi-v7a x86_64 x86
NATIVE := mozc/src/main/assets/mozc.data $(foreach abi,$(ABIS),mozc/src/main/jniLibs/$(abi)/libmozc.so)
APK := app/build/outputs/apk/debug/app-universal-debug.apk

.PHONY: help sdk doctor dictionaries native debug test lint check install clean
help:
	@echo 'make sdk           Install Android SDK packages using sdkmanager'
	@echo 'make doctor        Check local build prerequisites'
	@echo 'make dictionaries  Fetch the three pinned dictionaries'
	@echo 'make native        Build libmozc.so and mozc.data'
	@echo 'make [debug]       Build debug APKs including all four ABIs'
	@echo 'make test | lint   Run JVM tests or Android lint'
	@echo 'make check         Build APKs, run tests and lint'
	@echo 'make install       Install the universal debug APK via adb'
	@echo 'make clean         Clean Gradle outputs, keep native files and caches'

$(LOCAL_MANAGER):
	@mkdir -p tools
	curl -fLsS --retry 3 https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip -o tools/cli.zip
	echo "c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3  tools/cli.zip" | sha256sum -c -
	unzip -qo tools/cli.zip -d tools

sdk: $(filter $(LOCAL_MANAGER),$(SDKMANAGER))
	"$(SDKMANAGER)" --sdk_root="$(ANDROID_HOME)" 'platform-tools' 'platforms;android-35' \
		'build-tools;34.0.0' 'build-tools;35.0.0' 'ndk;$(NDK_VERSION)'

doctor:
	@for cmd in git curl unzip zip bunzip2 awk sha256sum gcc g++ python3; do \
		command -v "$$cmd" >/dev/null || { echo "Missing: $$cmd" >&2; exit 1; }; \
	done
	@python3 -c 'import sys; sys.exit(0 if sys.version_info >= (3,12) else "Python 3.12+ required")'
	@version=$$("$(if $(JAVA_HOME),$(JAVA_HOME)/bin/)javac" -version); echo "$$version"; \
		[[ $$version =~ ^javac\ (1[7-9]|2[0-3])([.]|$$) ]] || \
		{ echo "Gradle 8.11.1 / AGP 8.7.3 require JDK 17–23. Set JAVA_HOME to JDK 21." >&2; exit 1; }
	@missing=0; for file in "$(ANDROID_HOME)/platforms/android-35/android.jar" \
		"$(ANDROID_HOME)"/build-tools/{34.0.0,35.0.0}/aapt2 "$(ANDROID_NDK_HOME)/source.properties"; do \
		test -s "$$file" || { echo "Missing: $$file (see make sdk)" >&2; missing=1; }; \
	done; exit $$missing

$(BAZEL_FILE):
	@mkdir -p tools
	curl -fLsS --retry 3 "https://releases.bazel.build/$(BAZEL_VERSION)/release/$(@F)" -o "$@.part"
	echo "$(BAZEL_SHA256)  $@.part" | sha256sum -c -
	chmod +x "$@.part"
	mv "$@.part" "$@"

# Each upstream script produces its whole set in one invocation.
dictionaries: $(DICTS)
$(DICTS) &: scripts/fetch_dictionaries.sh scripts/filter_katakana_english.py
	./scripts/fetch_dictionaries.sh

native: doctor $(NATIVE)
	@for file in $(NATIVE); do test -s "$$file" || { echo "Empty: $$file" >&2; exit 1; }; done

$(NATIVE) &: $(DICTS) scripts/build_mozc.sh scripts/gen_system_dictionary.py $(wildcard patches/*.patch) patches/flick_geometry.inc
ifeq ($(BAZEL),$(CURDIR)/$(BAZEL_FILE))
	@$(MAKE) --no-print-directory $(BAZEL_FILE)
endif
	@for file in $(DICTS); do test -s "$$file" || { echo "Empty: $$file" >&2; exit 1; }; done
	./scripts/build_mozc.sh

debug: native
	$(GRADLE) :app:assembleDebug
	@test -s "$(APK)" && echo "$(APK)"

test:
	$(GRADLE) testDebugUnitTest

lint:
	$(GRADLE) lintDebug

check: debug test lint

install: debug
	"$(ANDROID_HOME)/platform-tools/adb" install -r "$(APK)"

clean:
	$(GRADLE) clean
