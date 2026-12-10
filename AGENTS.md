# エージェント向けメモ

## スタック

- Java 21
- Spring Boot 4.2.0（`spring-boot-starter-parent`）
- Maven Wrapper。Maven は 3.10.2。版は `.mvn/wrapper/maven-wrapper.properties` の `distributionUrl`
- Thymeleaf
- ポートは 8080。`src/main/resources/application.properties` の `server.port`
- JPA は使わない
- H2 は使わない

依存は次のとおり。

- `org.springframework.boot:spring-boot-starter-webmvc`
- `org.springframework.boot:spring-boot-starter-thymeleaf`
- `org.springframework.boot:spring-boot-starter-validation`
- `org.springframework.boot:spring-boot-starter-webmvc-test`（テストスコープ）
- `org.mozilla:rhino`（テストスコープ。`lesson.js` を実行する）

## コマンド

```
./mvnw -B verify
./mvnw spring-boot:run
mvnw.cmd -B verify
mvnw.cmd spring-boot:run
```

PIT（変異テスト）は、追加または変更した本番クラスの境目や分岐のテスト漏れを見る。`./mvnw -B verify` では動かない。

`scripts/pit-changed.sh <ベース>` が対象を決める。見るのはコミット済みの `HEAD` とベースの三点差分で、`src/main/java` の追加、変更、改名後の `.java` だけである。テスト、テンプレート、JSON、JS、削除だけのファイルは入らない。0 件なら成功して終わる。未コミットの変更は見ない。そのクラス名と、同じファイルの内部クラスと匿名クラスのための `クラス名$*` を、両方対象にする。

Unix と Windows の Git Bash では次を実行する。

```
./scripts/pit-changed.sh origin/main
bash scripts/pit-changed.sh origin/main
```

閾値のプロパティ名は `mutationThreshold` で、初期値は 100 である。例は `./scripts/pit-changed.sh origin/main -DmutationThreshold=80` である。HTML と XML は `target/pit-reports` に出る。生き残った変異（`SURVIVED` と `NO_COVERAGE`）は、クラス、行、変異の種類で標準出力と CI のジョブサマリーに出る。この一覧には `python3` が要る。報告書は `target/pit-reports/index.html` である。

テストで区別できない変異（等価変異）が出たときは、閾値を自分で下げず、その変異と理由を PR の説明に書いてリードに上げる。下げるかどうかはオーナーが決める。

## フォルダ

```
src/main/java/com/motothon/learning/
    LearningApplication.java
    controller/
    service/
    dto/
    lesson/
    repository/package-info.java
    exception/package-info.java
src/main/resources/application.properties
src/main/resources/static/lesson.js
src/main/resources/quizzes/
src/main/resources/templates/index.html
src/main/resources/templates/lessons/
src/main/resources/templates/fragments/
src/test/java/com/motothon/learning/controller/
src/test/java/com/motothon/learning/service/
src/test/java/com/motothon/fixtures/
scripts/pit-changed.sh
.github/workflows/ci.yml
```

## レイヤ

- controller は薄く、コンストラクタ注入を使う
- service が振る舞いを持つ
- repository は永続化用で、空である
- dto の型は record である
- exception はエラー型用で、空である

## レッスン

レッスンを足すときは、次の 3 つだけを足す。共通ファイルは編集しない。

- `Lesson` を実装した `@Component`
- `templates/lessons/{id}.html`。`body` に `th:data-lesson-id` を付け、`fragments/quiz :: quiz` と `fragments/sources :: sources` を `th:replace` する
- クイズを出すなら `quizzes/{id}.json`。ファイルが無いレッスンはクイズなし

`Lesson` は id、order、title、summary、`sourceClasses` を返す。id はケバブケースの `LessonId` である。

ページは `GET /lessons/{id}` である。ソースは `GET /api/lessons/{id}/sources` である。返すクラスは、そのレッスンの `sourceClasses` だけである。クイズのクラスは `sourceClasses` に入れない。

実行フォームは `lesson.js` が読む。`data-method` は GET、POST、PUT、DELETE。`data-path` の `{名前}` は、同じ名前の入力の値に置き換わる。`data-query="true"` の入力はクエリになる。`data-body="true"` の入力は、名前と値を JSON にまとめて `Content-Type: application/json` で送る。body の入力が無いときは body を付けない。

テンプレートにクイズの問題は書かない。`lesson.js` が `data-lesson-id` を見て `section#quiz` を埋める。

## クイズ

ファイルは `src/main/resources/quizzes/{lessonId}.json` で、中身は配列である。要素のフィールドは次のとおり。

- `id`。レッスン内で一意なケバブケース
- `prompt`。問題文
- `choices`。選択肢。2 つ以上
- `answer`。正解の番号。0 から始まり、最後の選択肢の番号まで
- `explanation`。解説

起動時に中身を確かめる。次のどれかなら起動しない。選択肢が 2 つ未満、`answer` が範囲外、`id` の重複、ファイル名に対応するレッスンが無い、JSON が壊れている。

`GET /api/lessons/{id}/quiz` は `id`、`prompt`、`choices` だけの配列を返す。`answer` と `explanation` は返さない。レッスンが無いときは 404。ファイルが無いときは `[]`。

`POST /api/lessons/{id}/quiz/answers` の本文は `{"answers":[{"id":"...","choice":0}]}` である。返す JSON は `correctCount`、`questionCount`、`results` である。`results` の要素は `id`、`correct`、`explanation` で、ファイルの並び順である。未回答は不正解で、解説は返す。正解の番号は返さない。`choice` が無い要素は 400 である。

次は 400 である。範囲外の `choice`（-1 と、選択肢の数と同じ値）、無い問題 `id`、同じ `id` が 2 回、壊れた JSON。本文は既存の 400 と同じ JSON で、`timestamp`、`status`、`error`、`message`、`path` を持つ。レッスンが無い POST は 404。

画面は `section#quiz` に選択肢と「採点」ボタンを出す。採点は `fetch` でその POST を送る。結果に正解数と、問題ごとの正誤と解説を出す。4xx のときはステータスと本文を出す。ファイルが無いときは「クイズはまだありません」と出す。

## 秘密情報

秘密、トークン、パスワード、本物の接続文字列をリポジトリに置かない。
