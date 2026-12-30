# 開発環境のセットアップ

1. android studio をダウンロードしてインストールする
2. device manager で create virtual device を選択し適当な仮想デバイスをインストールする API バージョンは36を選択
3. git clone でソースコードをチェックアウトする
4. firebase のプロジェクトページから google-services.json をダウンロードし app/ 配下に置く
5. ./gradlew signingReport を実行してフィンガープリントをコピー
6. firebase プロジェクト設定＞マイアプリ＞SHA1のフィンガープリント追加
7. 仮想デバイスの設定アプリ(Settings)を開き、Google アカウントにログイン
8. gradle の同期をとってから仮想デバイスにアプリをインストールして実行

対応する Android は 8.0 (API 26) 以上。

# Firebase エミュレータを使った開発

手元の Firebase エミュレータ (Auth と Firestore) につなぐと、本番にデータを残さずに動作を確認できる。
通信が PC 内で完結するため、通信を検査するネットワークで起きる証明書エラーも避けられる。

## 準備

- Firebase CLI (`npm install -g firebase-tools`)
- JDK 25 以上。firebase-tools 16 系のエミュレータの起動に必要。アプリのビルドは JDK 21

## 1コマンドで起動する

仮想デバイスと Firebase エミュレータを起動し、アプリを入れて開くところまでまとめて行う。Android Studio は不要。

```bash
scripts/run-with-emulators.sh
```

- 起動したら「ログインせずに利用する」を選ぶ
- 仮想デバイスを閉じるか Ctrl+C を押すと、起動したものをすべて止める。入力したデータは残らない
- 仮想デバイスがすでに動いているときは、データを消さないように中断する
- 仮想デバイスは一覧の先頭を使う。選ぶときは `AVD=<仮想デバイス名>` を前に付ける
- ライブラリの取得で証明書エラーが出るときは、Gradle の指定を後ろに付ける

  ```bash
  scripts/run-with-emulators.sh "-Dorg.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8 -Djavax.net.ssl.trustStoreType=KeychainStore"
  ```

## 個別に起動する手順

1. エミュレータを起動する。JDK 25 を指定する例 (macOS, Homebrew の openjdk@25)

   ```bash
   JAVA_HOME="$(brew --prefix openjdk@25)/libexec/openjdk.jdk/Contents/Home" PATH="$(brew --prefix openjdk@25)/bin:$PATH" firebase emulators:start --only auth,firestore
   ```

2. Android の仮想デバイスを起動する。Android Studio を開かなくても起動できる

   ```bash
   ~/Library/Android/sdk/emulator/emulator -avd <仮想デバイス名>
   ```

3. エミュレータ接続を指定してインストールする

   ```bash
   ./gradlew -PuseFirebaseEmulator=true installDebug
   ```

4. アプリを起動し「ログインせずに利用する」を選ぶ

データは http://127.0.0.1:4000 で確認できる。エミュレータを止めるとデータは消える。

## 注意

- `-PuseFirebaseEmulator=true` を付けないデバッグビルドは本番に接続する
- 接続先は `10.0.2.2` 固定のため、仮想デバイス専用。実機では使えない
- 接続先を切り替えた後は、前のログイン状態が残るのでアプリのデータを消す

  ```bash
  ~/Library/Android/sdk/platform-tools/adb shell pm clear net.eggc.ryoikumemo
  ```

- Google ログインは Google のサーバーと通信するため、手元だけでは完結しない

# 実機へのインストール

Android Studio を使わずに、本番の Firebase につながるアプリを入れる手順。

## 端末の準備 (初回だけ)

1. 「設定」→「デバイス情報」で「ビルド番号」を7回タップし、開発者向けオプションを表示する
2. 開発者向けオプションで「USB デバッグ」をオンにする
3. データ転送に対応した USB ケーブルでつなぎ、端末に出る確認を許可する。充電専用のケーブルは使えない

## 手順

1. アプリを作る。JDK は Gradle が取得した 21 を指定する

   ```bash
   JAVA_HOME="$(echo "$HOME"/.gradle/jdks/*/jbrsdk_jcef-21*/Contents/Home)" ./gradlew :app:assembleDebug
   ```

2. 端末が `device` と表示されることを確認する

   ```bash
   ~/Library/Android/sdk/platform-tools/adb devices
   ```

3. 入れる。`-d` は USB でつないだ端末を指すので、仮想デバイスを起動していても実機に入る

   ```bash
   ~/Library/Android/sdk/platform-tools/adb -d install -r app/build/outputs/apk/debug/app-debug.apk
   ```

別の端末にも入れる場合は、つなぎ替えて手順 3 だけを実行する。

## 注意

- `-PuseFirebaseEmulator=true` は付けない。付けて作ったアプリは実機で使えない
- `INSTALL_FAILED_UPDATE_INCOMPATIBLE` は、入っているアプリと署名が違う場合に出る。
  匿名ログインのままアンインストールするとデータを開けなくなるので、先に Google アカウントと連携するか CSV で書き出す
- `firestore.rules` を変えた場合は、先に本番へ反映する
- 共同編集する端末は、まとめて更新する。古いアプリは新しい記録の種類を「メモ」として表示する

# テスト

```bash
./gradlew :app:testDebugUnitTest
```

Repository のテストは、Firebase エミュレータと仮想デバイスを起動してから実行する。
実行するとエミュレータの Firestore のデータは消える。

```bash
./gradlew :app:connectedDebugAndroidTest
```

# Firestore のセキュリティルール

`firestore.rules` を正とする。Firebase コンソールでは直接編集しない。

エミュレータは `firebase.json` の指定に従って同じルールを読み込むので、本番に反映する前に手元で確認できる。
ルールを変えたときはエミュレータを再起動して確認する。

本番への反映は、コンソールに貼り付けて公開するか、次のコマンドで行う (`firebase login` が必要)。

```bash
firebase deploy --only firestore:rules
```

git の変更は自動では本番に反映されない。

# 開発の流れ

1. 課題は GitHub Projects の下書きで管理する
2. `main` から作業ブランチを作る
3. 修正してテストと仮想デバイスで確認する
4. PR は作らず、マージコミットを作って `main` に取り込む

   ```bash
   git switch main
   git merge --no-ff <作業ブランチ>
   git push origin main
   ```
