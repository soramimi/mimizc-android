# Arch Linux で mimizc-android をビルドする

x86_64 の Arch Linux と Bash を想定しています。リポジトリのルートで実行してください。Gradle は同梱の `./gradlew`、Bazel は Makefile が SHA-256 を検証して `tools/` に置く 9.0.2 を使います。Android Studio とクラウド用の ime-tools は不要です。

## 初回の準備

```bash
sudo pacman -S --needed base-devel git curl python jdk21-openjdk unzip zip bzip2
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"
```

既存の SDK を使う場合は ANDROID_HOME をその場所に合わせます。Makefile は JAVA_HOME が未設定なら Arch の上記 JDK を優先し、ANDROID_HOME が未設定なら ANDROID_SDK_ROOT、次に ~/Android/Sdk を使います。Python は 3.12 以上が必要です。

[Android 公式のコマンドラインツール](https://developer.android.com/studio#command-tools) の Linux 版をダウンロードし、公開されている SHA-256 を照合してください。新規 SDK の場合、ZIP 内の cmdline-tools ディレクトリを次のように配置します。既に sdkmanager が PATH にある場合、または Android Studio の SDK Manager で「Android SDK Command-line Tools (latest)」を導入済みの場合は展開不要です。

```bash
# ダウンロードした ZIP が 1 個の場合
mkdir -p "$ANDROID_HOME/cmdline-tools"
unzip "$HOME"/Downloads/commandlinetools-linux-*_latest.zip -d "$ANDROID_HOME/cmdline-tools"
mv -T "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
```

```bash
make sdk
make doctor
```

`make sdk` は sdkmanager で Platform-Tools、SDK Platform 35、Build-Tools 34.0.0 と 35.0.0、NDK r29 を導入します。ライセンスは表示内容を確認して操作してください。SDK の場所には自分のユーザーが書き込めるディレクトリを選びます。sdkmanager が別の場所にある場合は `make sdk SDKMANAGER=/path/to/sdkmanager` で指定できます。必要なパッケージが揃っていれば `make sdk` は省略できます。

## ビルド

```bash
make
```

初回は辞書 3 種類を取得し、固定コミットの Mozc に同梱パッチを適用して 4 ABI の libmozc.so と mozc.data を作り、debug APK を生成します。初回はネット接続が必要です。ネイティブビルドには数十分以上かかる場合があります。通常の Kotlin や配列 JSON の変更では辞書とネイティブ成果物を再利用します。

全 ABI 対応の APK は `app/build/outputs/apk/debug/app-universal-debug.apk` です。

| コマンド | 内容 |
|---|---|
| `make help` | ターゲット一覧 |
| `make dictionaries` | 追加辞書を取得 |
| `make native` | 辞書とネイティブ成果物を準備 |
| `make debug` | 引数なしの make と同じ |
| `make test` / `make lint` | JVM 単体テスト / Android lint |
| `make check` | debug APK 生成、単体テスト、lint を順に実行 |
| `make install` | adb で接続端末に Universal 版をインストール。IME の有効化は端末の設定から行う |
| `make clean` | Gradle のビルド出力を削除。辞書、Mozc、Bazel のキャッシュは保持 |

既存の Bazel 9.0.2 を使う場合は `make BAZEL="$(command -v bazel)"` と指定します。NDK の場所は ANDROID_NDK_HOME で変更できます。依存関係を取得済みなら `make GRADLE_FLAGS='--offline --no-configuration-cache'` で Gradle の通信を止められます。辞書や Mozc の取得にはこの指定は効きません。

Mozc を直接変更した後など、ネイティブビルドのスクリプトを再実行するには `make -W scripts/build_mozc.sh native` を使います。上流の固定 SHA とパッチ、辞書の詳細は [ビルド資料](build.md)、端末での確認方法は [Phase 2 の記録](phase2.md) を参照してください。
