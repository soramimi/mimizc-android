# Phase 6　品質・互換性検証

検証の基準は Phase 5 の `cfccb39`。端末での確認と JVM での検査を区別する。対象の minSdk は 24、targetSdk は 35。テストに使うのは合成データのみ。

## 1. 入力面と入力先の切替

`adb devices -l` は接続先 0 件。SDK に emulator とシステムイメージがなく、AVD と `/dev/kvm` もない。実機・エミュレーターでのアプリ間切替は未確認。

Robolectric 4.14.1 の API 24 と 35 で切替テストが成功した。[ImeCompatibilityTest](../app/src/test/java/io/github/soichi11208/zinna/ime/ImeCompatibilityTest.kt) は IME サービスに EditText の InputConnection を渡し、キーボード View に押下と解放を送る。日本語 → 英数 → 記号 1 → 記号 2 と切り替えて数字を入力し、入力先を変えた後の数字が新しい欄にだけ入ることを検査する。別プロセスのアプリ切替や OS の IME 選択は再現しない。Android 用の libmozc.so はホスト JVM でロードされず、辞書変換や学習は検証対象外。

端末ではブラウザ、メッセージアプリ、エディタ、WebView 間で `nihongo` の変換と確定、英数の `make -j8`、未確定のままのフォーカス移動、IME 切替、バックグラウンド復帰を試す。旧設定の復元後も QWERTY が開くことを確認する。
