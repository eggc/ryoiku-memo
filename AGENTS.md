# アプリケーション概要

発達障害やその他の障害を持つ子供の療育記録を取るためのアプリです。
主に父親と母親が共同で記録・閲覧することを想定しています。

## 主な機能

- **ノート**: 記録の基本単位。一人が複数のノートを管理でき、他のユーザーと「共同編集」が可能です。
- **タイムライン**: メイン画面。ノート内の記録（旧スタンプ）を時系列で表示します。
  - **同期**: 月の表示時に取得します。他の端末の変更は、開き直すか引っ張って更新するまで反映されません（詳細は「タイムライン同期」）。
  - **フィルタリング**: 全ての記録種別ごとに表示を絞り込めます。フィルタ状態は月移動時も維持されます。
  - **タイムラインアイテム（旧名称スタンプ）**: 「ねる」「おきる」「メモ」「おでかけ」などのイベントを記録。
    - **詳細入力**: 記録時に日付・時刻・詳細を必ず確認・編集できるフローを採用。
    - **履歴補完**: 「メモ」以外の種別では、過去の入力履歴をアコーディオン方式で参照し、素早く入力できます。
- **ツール**
  - **タスク**: ノートごとに Todo を管理できます。未完了/完了の状態管理と、追加・削除が可能です。
  - **睡眠グラフ**: 睡眠・起床記録から睡眠時間を視覚化（月単位）します。
  - **タイマー**: 残り時間がパイで表示されるので視覚優位の特性を持った子供にもわかりやすいタイマーです。
- **設定**
  - **ログイン**: Firebase Auth を使用。Google ログインと匿名ログインがあり、どちらも Firestore に保存します。
  - **インポート・エクスポート**: ノート単位で CSV 形式の書き出し・取り込みが可能です。

# 設計・構成の知見

## 実行環境
- **Java**: 21
- **Android Gradle Plugin (AGP)**: 8.5.0 以上
- **Gradle**: 8.13 以上
- **ビルド設定**: `gradle/gradle-daemon-jvm.properties` によりビルド環境の JDK を 21 に固定しています。

## アーキテクチャとパッケージ構成
機能単位でパッケージを分割し、関心の分離を徹底しています。
```
net.eggc.ryoikumemo/
├── ui/                     # UIレイヤー
│   ├── MainViewModel.kt    # アプリ全体の共通状態（ノート、Auth等）を管理
│   ├── AppDestinations.kt  # ナビゲーション定義
│   ├── components/         # 共通部品 (MonthSelector等)
│   └── feature/            # 機能単位のパッケージ
│       ├── timeline/       # タイムライン画面（Screen, MonthPage, Card等）
│       ├── stamp/          # きろく入力・ダイアログ
│       ├── task/           # タスク管理画面
│       ├── graph/          # グラフ表示ロジック
│       ├── note/           # ノート切り替え・管理
│       └── settings/       # 設定・アカウント・規約
├── data/                   # データレイヤー
│   ├── NoteRepository.kt       # ノート・共有管理
│   ├── TimelineRepository.kt   # スタンプ・記録管理
│   ├── TaskRepository.kt       # タスク管理
│   ├── Firestore*.kt           # Firestore実装
│   ├── HybridTimelineRepository.kt  # Room と Firestore の併用
│   ├── local/                  # Room
│   └── AppPreferences.kt       # 端末の設定（SharedPreferences）
```

## テスト戦略
エミュレータの起動やテストの実行手順は `README.md` を参照してください。

- **ユニットテスト**: ロジックの検証は JVM 上で高速に実行します。対象は `app/src/test/` です。
- **インストルメンテーションテスト (Android Test)**: Repository 等、実機/エミュレータが必要なテスト。`FirestoreEmulatorRule` を使用し、テスト実行時にデータをクリアしてエミュレータ上で行います。
- **カバレッジ (Jacoco)**: `./gradlew :app:jacocoTestReport`。レポートは `app/build/` 配下に作成します。

## セキュリティ
- `firestore.rules` を正とします。コレクションやフィールド、共有の仕組みを変えるときは、ルールも見直してください。
- `sharedNotes` は ID を指定した取得だけを許可します。一覧取得は許可しないでください。
- このリポジトリは公開されています。未修正の脆弱性は、コードのコメント、コミットメッセージ、issue に書かないでください。

## 開発の流れ
- 課題は GitHub Projects の下書きで管理します。
- commit と push は、指示があるときだけ行います。
- PR は作りません。作業ブランチを `git merge --no-ff` で `main` に取り込みます。
- 対応する Android は 8.0 (API 26) 以上です。

## UI/UX 方針
- **一貫した操作感**:
  - 月移動には `HorizontalPager` を使用。
  - データ操作時（追加・更新）には `CircularProgressIndicator` 付きのオーバーレイを表示し、通信中のラグによる誤操作を防止します。
- **ダイアログ設計**:
  - `AlertDialog` 内の入力欄は `fillMaxWidth(0.8f)` 程度に抑え、左右の余白を確保することで、キーボードやサジェスト表示時もボタンが見失われないようにします。
  - サジェストは `ExposedDropdownMenu` ではなくアコーディオン方式を採用し、ダイアログ自体の伸縮でボタンの隠れを回避します。

## 実装ガイドライン
- **MainActivity の軽量化**: `MainActivity` はナビゲーション host と、アプリ全体で共有されるダイアログ（スタンプ編集など）の管理に限定。
- **データストリーム**: データの取得には `Flow` を使用し、`collectAsState` で UI に反映します。
- **非推奨 API への対応**:
  - `ClickableText` ではなく `Text` と `AnnotatedString` のリンク機能を使用。
- **エラーハンドリング**: Firestore の権限エラー等でアプリがクラッシュしないよう、リスナー内での安全な空リスト返却を徹底。

## タイムライン同期
- **責務分離**:
  - `FirestoreTimelineRepository`: Firestore 専用（リモート read/write のみ）。
  - `TimelineLocalDataSource`: Room 専用（ローカル read/write のみ）。
  - `HybridTimelineRepository`: local-first のオーケストレーション。
- **local-first フロー**:
  - 月表示はまず Room の月次データを返し、その後 Firestore 取得結果で月データを置換して再表示。
  - 保存・削除はローカル先行で反映し、その後 Firestore に反映。
- **タイムスタンプ設計**（`timeline_stamps`）:
  - `local_synced_at`: ローカルへ反映した時刻。
  - `remote_updated_at`: Firestore ドキュメントの `updatedAt`（サーバー時刻）。
- **`remote_updated_at` の更新タイミング**:
  - Firestore から読み取ったときにセットされる。
  - ローカル先行保存の直後は `remote_updated_at` が `null` の場合がある（次回のリモート取得で埋まる）。

### ノート選択時のタイムライン表示フロー（現行）
- `MainViewModel.selectNote()` で `currentNote` を更新し、遷移先を `TIMELINE` に設定する。
- `MainActivity` は `currentNote` を `TimelineScreen` に渡し、`TimelineMonthPage` で `getTimelineItemsForMonthFlow(ownerId, noteId, month)` を購読する。
- 実体リポジトリは `HybridTimelineRepository`（`FirestoreTimelineRepository` + `TimelineLocalDataSource`）を使用する。

### データ取得順（1か月表示時）
1. まず Room から当月データを取得して即時表示（local-first）。
2. Firestore `timeline_meta` の `revision` を取得。
3. ローカル保存済み `lastServerSyncAt`（= その月の最終同期 revision）と比較し、ローカルが同等以上ならリモート再取得を省略。
4. ローカルが古い場合のみ Firestore 当月データを取得し、Room の当月データを置換して再表示。
5. 同期後に `timeline_sync_state.lastServerSyncAt` を最新 revision へ更新。

### ローカルと Firestore の関係
- **表示の主データ源**: Room（UI は主にローカルを描画）。
- **正データ源**: Firestore（必要時に月単位で再取得してローカルを更新）。
- **更新時の反映順**: 保存・削除はローカル先行、その後 Firestore 反映。
- **変更検知の軸**: Firestore 側で保存・削除時に `timeline_meta.revision` を increment し、次回表示時の再取得判定に利用。
- **手動更新（Pull-to-refresh）**: one-shot でリモート取得→ローカル置換→再描画。
