# Phase 1　無改造の Zinna-IME をビルドする

現在の mimizc-android を Arch Linux でビルドする場合は [Makefile の使い方](arch-linux.md) を参照。

実行結果と未検証項目は [Phase 1 の記録](phase1.md) を参照。
目的は [調査時の上流](architecture.md) と同じ配列、Mozc パッチ、辞書で比較用 APK を作ること。以下は Linux x86_64、Bash 用。作業場所は **Zinna-IME のルート**。Phase 2 以降の mimizc-android 自体のビルドは [専用化後の手順](phase2.md) を参照。

## Phase 0 で確認した範囲

| 検証 | 結果 |
|---|---|
| 上流・Mozc の SHA、パッチ | 下記 SHA を確認。別の Git インデックスに 0001〜0007 を順に適用でき、適用後の protocol/*.proto 全 9 件が上流同梱版と一致。 |
| 配列 | 一時出力先で QWERTY 4 面の再生成結果が全て同梱版と一致。フリックは下記の差異あり。 |
| ビルド環境 | SDK 35 で検証用 APK、NDK r29 で Android 24 向け ARM64 共有ライブラリを生成。Bazel query で //data_manager/oss:mozc.data を解決。 |
| 上流 JVM テスト | キャッシュ済み依存で両モジュールの testDebugUnitTest を --offline、--rerun で再実行。XML 10 件で app 59 件、mozc 9 件合格。失敗・エラー・スキップ各 0。 |
| Gradle タスク | `:app:assembleDebug testDebugUnitTest lintDebug` の --dry-run 成功。APK 作成・lint 本体は未実行。 |
| Phase 1 に残す確認 | 追加辞書の一括取得、Mozc の実ビルド、IME の APK 作成・中身の検査、lint、端末入力。ADB 接続端末なし、クラウドに /dev/kvm なし。 |

### README と実装の差分

- README の浅い clone は Mozc の最新 HEAD を取る。build_mozc.sh は既存の異なる SHA を警告だけで使うため、下記では固定 SHA を先に取得する。
- **辞書取得 → ネイティブビルド** の順を守る。README の記載順では初回の dictionary10.txt が空になる。scripts/build_mozc.sh、scripts/gen_system_dictionary.py と `docs/fdroid/io.github.soichi11208.zinna.yml` の順序を優先する。F-Droid 定義は旧版 0.1.1、NDK r27c 用なのでコミットや成果物名は流用しない。
- **配列は追跡済みの 8 ファイルを使う。** scripts/gen_flick_layout.py は 3 面と patches/flick_geometry.inc を生成する。固定 SHA で実行すると flick_symbol.json 先頭の「!?#」→ flick_symbol2 が Undo になり、flick_symbol2.json 自体も生成されない。ほかの 2 面と geometry は一致した。無改造比較では再生成しない。QWERTY の編集時だけ `python3 scripts/gen_qwerty_layout.py` を使う。

## 1. 環境とソースを固定する

| 項目 | 構成・根拠 |
|---|---|
| Java / Gradle | 上流は JDK 17 以上、Java/Kotlin ターゲット 17。クラウドは Temurin 21.0.8、Gradle 8.11.1（gradle/wrapper/gradle-wrapper.properties と同版）。 |
| Android | compileSdk / targetSdk 35、minSdk 24。platforms;android-35、build-tools;35.0.0 と 34.0.0、platform-tools、ndk;29.0.14206865。app/build.gradle.kts と mozc/build.gradle.kts 参照。 |
| プラグイン・ライブラリ | gradle/libs.versions.toml で AGP 8.7.3、Kotlin 2.1.0、Compose BOM 2024.12.01、serialization JSON 1.7.3、protobuf plugin 0.9.4、protoc / javalite 4.28.3、JUnit 4.13.2。settings.gradle.kts は Google Maven、Maven Central、Gradle Plugin Portal を使用。 |
| ネイティブ | Python 3.12 以上（環境は 3.12.14）、Bazel 9.0.2（Mozc src/.bazeliskrc）、NDK r29（src/build_tools/update_deps.py）。Git、curl、unzip、zip、bzip2、awk、sha256sum、GCC/G++、make、libc 開発環境が必要。 |
| 資源 | クラウドの CPU 割当は 4 コア相当、メモリ上限 32 GiB。Gradle は 4 ワーカー。Bazel の全 ABI とホスト用生成器のキャッシュを共用し、初回は空き容量を監視する。フルビルドの所要量は未計測。 |

クラウドでは各シェルで次を実行する。activate は SDK、NDK、PATH、GRADLE_USER_HOME と Java のプロキシ・CA を設定する。スナップショットにない場合は環境のインストールスクリプトで再作成する。別環境では上表を準備し、JAVA_HOME、ANDROID_HOME、ANDROID_NDK_HOME を指定、下記の gradle を上流の ./gradlew に置き換える。

```bash
set -euo pipefail
source /workspace/ime-tools/activate
javac -version
gradle --version
python3 --version
bazel --version
grep Pkg.Revision "$ANDROID_NDK_HOME/source.properties"
df -h /workspace
zinna=3ae2cb2177a9ebc6661e674de5930ff522b632da
mozc=3f235b4eb6fcff7d14ef5f0fb8ee56de7ee4c732
root=/workspace/scratch/upstream
fetch_pinned() {
  local dir=$1 url=$2 sha=$3
  if [ ! -e "$dir" ]; then
    git init -q "$dir"
    git -C "$dir" remote add origin "$url"
    git -C "$dir" fetch --depth=1 origin "$sha"
    git -C "$dir" checkout --detach FETCH_HEAD
  fi
  test -d "$dir/.git"
  test "$(git -C "$dir" rev-parse HEAD)" = "$sha"
  test -z "$(git -C "$dir" status --porcelain)"
}
fetch_pinned "$root" https://github.com/soichi11208/Zinna-IME.git "$zinna"
cd "$root"
fetch_pinned third_party/mozc https://github.com/google/mozc.git "$mozc"
```

この確認は初回の未変更ツリー用。既存の SHA や変更が合わない場合は作業を保存して別の空ディレクトリを root に指定する。ビルド後は Mozc にパッチが残る。再試行時に既存作業を reset しない。上流側で無視される third_party 以下も確認する。

## 2. 辞書とネイティブ成果物を作る

ネットワークは取得時だけ必要。GitHub、raw.githubusercontent.com、Bazel Central Registry と依存アーカイブ、dl.google.com、repo.maven.apache.org、plugins.gradle.org 等を使う。辞書の取得先と利用条件は末尾に記載。失敗時はコマンド、URL、HTTP 状態、必要な許可を記録し、証明書検証やハッシュ照合を無効にしない。

```bash
./scripts/fetch_dictionaries.sh
for name in dic-nico-intersection-pixiv katakana-english jawiki; do
  test -s "third_party/dictionaries/$name.txt"
done
wc -l third_party/dictionaries/*.txt
# パッチ不適合を「適用済み」と誤認しないよう、未変更の Mozc で順に検査
(
  tmp=$(mktemp -d)
  export GIT_INDEX_FILE="$tmp/index"
  git -C third_party/mozc read-tree HEAD
  for p in "$PWD"/patches/*.patch; do
    git -C third_party/mozc apply --cached "$p"
  done
)
export BAZEL="$(command -v bazel)"
./scripts/build_mozc.sh
test -s third_party/mozc/src/data/dictionary_oss/dictionary10.txt
test -s mozc/src/main/assets/mozc.data
for abi in arm64-v8a armeabi-v7a x86_64 x86; do
  test -s "mozc/src/main/jniLibs/$abi/libmozc.so"
done
for f in third_party/mozc/src/protocol/*.proto; do
  cmp "$f" "mozc/src/main/proto/protocol/${f##*/}"
done
git diff --exit-code -- app/src/main/assets/layouts mozc/src/main/proto patches
```

- fetch_dictionaries.sh は取得物を third_party/dictionaries に置く。最初と最後の配布ファイルはスクリプト内の SHA-256 を照合。英語辞書は固定 Git コミットから C.UTF-8 の awk と filter_katakana_english.py で音写を抽出する。最低件数は順に 1 万、1 万、50 万。中断後に一部だけ残っても build_mozc.sh は進めるため、3 件とも確認する。
- build_mozc.sh は patches/*.patch を順に適用する。0001 は入力補正と flick_geometry.inc、0002 は Android Keystore とプロファイル、0003 は JNI 応答削減、0004 は左文脈と助詞順位、0005 は辞書上限、0006 はシステム辞書追加、0007 は候補の読み区間。Phase 1 では全て保持する。
- gen_system_dictionary.py が読み・左右 ID・コスト・表層形の 5 列に変換する。追加辞書は mozc.data に組み込まれる。古い NOTICE の assets/dictionaries 表記と実際の配置は異なる。
- スクリプトが NDK を Mozc の src/third_party/ndk/android-ndk-r29 にリンクする。src で `bazel build package --config oss_android --config release_build`、次に `bazel build //data_manager/oss:mozc.data --config oss_linux --config release_build` を実行。前者の native_libs.zip と後者のホスト生成データを分ける。ホストツールは Android 構成では使えない。
- :mozc は上記 .so・データと protocol/*.proto から生成する Java lite を提供し、:app が implementation(project(":mozc")) で参照する。Gradle 単独の成功だけでは JNI や辞書の存在を保証できない。

## 3. APK・テスト・lint の検査

```bash
gradle --max-workers=4 --no-configuration-cache :app:assembleDebug
gradle --max-workers=4 --no-configuration-cache testDebugUnitTest
gradle --max-workers=4 --no-configuration-cache lintDebug
git status --short
find app/build/outputs/apk/debug -name '*.apk' -print
apk=app/build/outputs/apk/debug/app-universal-debug.apk
test -s "$apk"
apksigner verify "$apk"
aapt2 dump badging "$apk" | sed -n '1p'
python3 - "$apk" <<'PY'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    files = ['assets/mozc.data']
    files += ['lib/' + abi + '/libmozc.so' for abi in ('arm64-v8a','armeabi-v7a','x86_64','x86')]
    files += ['assets/layouts/qwerty_' + p + '.json' for p in ('kana','ascii','symbol','symbol2')]
    for path in files:
        assert z.getinfo(path).file_size > 0, path
    assert z.testzip() is None
PY
sha256sum "$apk"
```

app の splits.abi は 4 ABI と universal を有効化している。実際の出力名は同ディレクトリの output-metadata.json と照合する。debug の applicationId は `io.github.soichi11208.zinna.debug`。リリース鍵は不要。両モジュールの build/test-results/testDebugUnitTest/TEST-*.xml で実行数・失敗・スキップを、build/reports/ 以下で lint の指摘を記録する。CI では SHA、ツール版、辞書件数、APK ハッシュ、各コマンドの終了状態とレポートを保存する。

## 4. 端末で基準動作を記録する

API 24 以上の専用テスト端末で行う。arm64-v8a を優先し、可能なら x86_64 でも比較する。複数端末がある場合は ANDROID_SERIAL を指定する。既存の同一 ID アプリが別署名ならデータを消さずに別のテスト端末を使う。

```bash
adb devices
adb shell getprop ro.build.version.sdk
adb shell getprop ro.product.cpu.abi
previous=$(adb shell settings get secure default_input_method | tr -d '\r')
adb install -r "$apk"
adb shell ime list -a -s
ime=io.github.soichi11208.zinna.debug/io.github.soichi11208.zinna.ime.ZinnaImeService
adb shell ime list -a -s | tr -d '\r' | grep -Fx "$ime"
adb shell ime enable "$ime"
adb shell ime set "$ime"
```

ランチャーから設定を開き、初期方式を記録後に QWERTY を選択。通常のテキスト欄で以下を行い、OS、ABI、APK ハッシュ、操作、実際の表示・確定結果を残す。個人の入力履歴は使用しない。

| 操作 | 観察点 |
|---|---|
| kana、nihon を小文字で入力し候補を選択 | かな合成、候補の読みと表示、選択した文字列の一度だけの確定 |
| 合成中と待機中に「空白」、Enter、削除長押し | 変換と改行の違い、未確定の消去、離指後の停止 |
| 英数 → Shift → abc、Shift 2 回 → abc | 一回だけの大文字、ロックと解除、かなへの復帰 |
| ?123 → 数字 → 第 2 記号面 → ABC → かな | 数字・記号の直接入力、合成中の切替時の確定、両面からの戻り先 |
| 別の入力欄・アプリへ移動、オフラインで再入力 | 古い未確定列の誤確定なし、端末内変換が継続 |

終了後は同じシェルで `adb shell ime set "$previous"` により元の IME に戻す。今回初めて有効にした場合だけ `adb shell ime disable "$ime"` で解除する。端末がなければ実機項目は未検証として残す。

## ライセンスと配布前の確認

上流の固定 SHA にある LICENSE、NOTICE、著作権表示を保持する。派生版の名称、アイコン、識別子の変更は無改造比較後に行う。

| 対象 | 根拠と対応 |
|---|---|
| Zinna-IME | [LICENSE](https://github.com/soichi11208/Zinna-IME/blob/3ae2cb2177a9ebc6661e674de5930ff522b632da/LICENSE) は **Unlicense OR MIT-0**。一方 README.md、NOTICE、F-Droid 定義は **Apache-2.0**。Apache 2.0 と断定せず、取り込み・再配布前に上流へ適用範囲を確認する。Apache 適用時はライセンス全文、NOTICE、変更ファイルの変更表示を用意する。 |
| Mozc | [LICENSE](https://github.com/google/mozc/blob/3f235b4eb6fcff7d14ef5f0fb8ee56de7ee4c732/LICENSE) は BSD 3-Clause。ソース・バイナリの著作権、条件、免責表示を維持し、著作者名を推薦に使わない。 |
| Mozc 辞書 | [dictionary_oss/README.txt](https://github.com/google/mozc/blob/3f235b4eb6fcff7d14ef5f0fb8ee56de7ee4c732/src/data/dictionary_oss/README.txt) に IPAdic の著作権・免責と沖縄辞書の Public Domain Data 表記。バイナリ配布時も必要な通知を同梱する。 |
| Bootstrap Icons | NOTICE によると app/src/main/res/drawable/ の ic_clipboard.xml、ic_undo.xml は MIT。著作権と許諾文を保持する。 |

下表のリンクは fetch_dictionaries.sh が固定する各コミットの README。GitHub のリポジトリ名と取得対象を示す。

| 取得元・対象 | データの扱い |
|---|---|
| [ncaq/dic-nico-intersection-pixiv](https://github.com/ncaq/dic-nico-intersection-pixiv/blob/db8953c31d30528515d9d1ccf103cd337f4a108d/README.md) の public/dic-nico-intersection-pixiv-google.txt | コードは MIT。生成物は著作権を主張しないとの声明。収集元を含む再配布許諾の範囲は別途確認する。 |
| [KEINOS/google-ime-user-dictionary-ja-en](https://github.com/KEINOS/google-ime-user-dictionary-ja-en/blob/7d241dafcf6ee1f9eafefc0ae7a929c095860246/README.md) のカタカナ英語辞典 | EDICT 由来の CC BY-SA 3.0。利用元、帰属、ライセンス、抽出・加工内容を示し、派生辞書の継承条件を維持する。 |
| [utuhiro78/mozcdic-ut-jawiki](https://github.com/utuhiro78/mozcdic-ut-jawiki/blob/88dddd9d7bc5657861aff3820fd2abc7d5186851/README.md) の mozcdic-ut-jawiki.txt.bz2 | 日本語 Wikipedia 由来の CC BY-SA。README は版番号を明記していない。読み・表層形の抽出と再整形を記録し、帰属、適用版、継承条件を配布前に確認する。 |

追加辞書を一体化した mozc.data についても、提供すべき表示と継承条件の範囲を確認する。Phase 0 で配布可否の法的判断は行っていない。
