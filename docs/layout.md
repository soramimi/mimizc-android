# QWERTY 配列を変更する

編集するのは [app/src/main/assets/layouts/](../app/src/main/assets/layouts/) の JSON。1 面だけの変更なら 1 ファイルで完結する。Phase 4 からはこの JSON を直接 APK に同梱する。生成スクリプトの実行は不要で、端末内のファイルによる上書きも行わない。

| ファイル | 入力方式 | 標準の切替先 |
|---|---|---|
| [qwerty_kana.json](../app/src/main/assets/layouts/qwerty_kana.json) | 日本語ローマ字 | 英数 |
| [qwerty_ascii.json](../app/src/main/assets/layouts/qwerty_ascii.json) | 英数字 | かな、記号 1 |
| [qwerty_symbol.json](../app/src/main/assets/layouts/qwerty_symbol.json) | 英数字、記号を直接挿入 | 英数、記号 2 |
| [qwerty_symbol2.json](../app/src/main/assets/layouts/qwerty_symbol2.json) | 英数字、記号を直接挿入 | 英数、記号 1 |

## キーを読む

日本語面の読点は「、」を描き、Mozc に半角のカンマを渡す。

```json
{"id": "u002c", "label": "、", "action": {"type": "input", "text": ","}}
```

- 面の `id` はファイル名から拡張子を除いた値。面の `label` と `inputStyle` を残す。日本語面は `QWERTY_HIRAGANA`、残りは `QWERTY_HALFWIDTH_ASCII`。
- キーの `id` は面内で一意の空でない文字列。移動や表示変更でも維持する。別の面では同じ ID を利用できる。新しいキーには新しい ID を付ける。
- `label` はキーの表示。文字や記号を使う。動作は `action` で決まる。Shift 中は `input` の表示と送信文字をそれぞれ大文字にする。
- `style` は描画用の区分で、既定は `CHARACTER`。機能キーには `MODIFIER`、Enter には `ACTION` を使用。フラット表示では待機中の背景を描かない。
- `repeatable` の既定は false。true なら押下直後に 1 回、400 ms 後から 70 ms ごとに出力し、離したときには出力しない。Shift と面切替には指定できない。

| action.type | 引数と動作 |
|---|---|
| input | `text` を Mozc へ。ローマ字は小文字を使う |
| symbol | 合成中の文字を確定し、`text` をそのまま挿入 |
| layout | `layoutId` の面へ移動。Shift は解除 |
| shift | 英数面でオフ → 1 文字 → ロック → オフ |
| space / convert | space は空白処理。convert は合成中に変換し、待機中は Enter と同じ処理 |
| backspace / enter / undo | 削除、確定または入力欄のアクション、元に戻す |
| cursor_left / cursor_right | 合成中は Mozc へ左右キーを送り、それ以外は編集先へ方向キーを送る |

## 位置と大きさ

`rows` は上から順、各行の `keys` は左から順。行の `weight` は高さ、キーの `weight` は幅の比率で、どちらも既定は 1。正の有限値を使う。行の `padStart` と `padEnd` は左右の空きで、キー幅と同じ単位を使う。既定は 0。画面の px 数は書かない。

標準の各行は余白を含めて合計 10。ホーム段は 9 キーに左右 0.5 ずつを加える。行幅の合計は同一面でそろえる。幅 400 px、合計 10 の行で重み 1.5 のキーは 60 px を占める。ここから左右にテーマの隙間を引いた矩形を描画とタッチで共用する。隙間は押せない。高さは行数と設定値から求め、利用できる高さを各行の重みに比例配分する。

## 英数面を編集する例

1. **数字列を追加**　記号 1 の `rows[0]` を行ごと英数面の `rows` の先頭に挿入する。行間にカンマを入れる。10 個の `symbol` キーで合計 10 になる。
2. **幅を変更**　最下段の Enter の `weight` を 2.0 から 1.6 に変更する。幅変更だけなら Space を 3.4 から 3.8 に広げる。
3. **カーソルを配置**　次の 3 キーで元の Space を置き換える。合計は 3.8。移動するときは `keys` 内で各オブジェクトを丸ごと移す。別の行へ移す場合は両方の行幅を調整する。

```json
[
  {"id": "cursor_left", "label": "←", "action": {"type": "cursor_left"}, "weight": 0.8, "repeatable": true, "style": "MODIFIER"},
  {"id": "space", "label": "␣", "action": {"type": "space"}, "weight": 2.2, "repeatable": true},
  {"id": "cursor_right", "label": "→", "action": {"type": "cursor_right"}, "weight": 0.8, "repeatable": true, "style": "MODIFIER"}
]
```

上の配列の中身だけを既存の `keys` に入れる。JSON にはコメントや末尾カンマを書けない。

## 確認方法

[ビルド環境](arch-linux.md) でリポジトリのルートから実行する。

```sh
make test
make check
make install
```

最後のコマンドは adb 接続端末で試す場合だけ実行する。入力方式を有効化し、表示、各キーの中央と境界、Shift、長押し、記号からの復帰を確認する。面の追加や新しい種類の動作は Kotlin 側の対応が必要になる。

実装は [keyboard](../app/src/main/java/io/github/soichi11208/zinna/keyboard/) の KeyboardLayout.kt が型、QwertyPlane.kt が復号と検証、KeyPlacement.kt が矩形と当たり判定、QwertyKeyboardView.kt が描画とタッチ、ShiftState.kt が大文字化を担当する。KeyPress.kt は押下中のキーを保持し、Shift 以外のアクションは [ZinnaImeService.kt](../app/src/main/java/io/github/soichi11208/zinna/ime/ZinnaImeService.kt) が処理する。

## 編集例をまとめて試す

上記 3 点をまとめた [実験用の差分](layout-example.patch) は、標準の英数面だけに適用できる。英数面の作業中の変更がない状態で実行する。

```sh
git apply --check docs/layout-example.patch
git apply docs/layout-example.patch
make check
```

ビルド済みの APK を試したら、次の操作で元の 4 行に戻して再ビルドする。

```sh
git apply -R docs/layout-example.patch
make check
```

実験結果と端末での確認項目は [Phase 4 の検証記録](phase4.md) を参照。
