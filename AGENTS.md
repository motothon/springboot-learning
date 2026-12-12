# エージェント向けメモ

## スタック

- Java 21
- Spring Boot 4.2.0（`spring-boot-starter-parent`）
- Maven Wrapper。Maven は 3.10.2。版は `.mvn/wrapper/maven-wrapper.properties` の `distributionUrl`
- Thymeleaf
- ポートは 8080。`src/main/resources/application.properties` の `server.port`
- JPA（`spring-boot-starter-data-jpa`）。エンティティは API では返さない
- H2 のメモリ DB。URL は `jdbc:h2:mem:learning;DB_CLOSE_DELAY=-1`。再起動すると空に戻る。H2 のコンソールは有効にしない。接続文字列にパスワードは入れない

依存は次のとおり。

- `org.springframework.boot:spring-boot-starter-webmvc`
- `org.springframework.boot:spring-boot-starter-thymeleaf`
- `org.springframework.boot:spring-boot-starter-validation`
- `org.springframework.boot:spring-boot-starter-data-jpa`
- `com.h2database:h2`（runtime）
- `org.springframework.boot:spring-boot-starter-webmvc-test`（テストスコープ）
- `org.mozilla:rhino`（テストスコープ。`lesson.js` を実行する）

## コマンド

```
./mvnw -B verify
./mvnw spring-boot:run
mvnw.cmd -B verify
mvnw.cmd spring-boot:run
```

PIT（変異テスト）は、追加または変更した本番クラスの境目や分岐のテスト漏れを見る。`./mvnw -B verify` では動かない。Unix と Git Bash では `./scripts/pit-changed.sh origin/main`。

数える壊し方は、境目の比較（`CONDITIONALS_BOUNDARY`）、条件の否定（`NEGATE_CONDITIONALS`）、条件の削除（`REMOVE_CONDITIONALS_EQUAL_IF`、`REMOVE_CONDITIONALS_EQUAL_ELSE`、`REMOVE_CONDITIONALS_ORDER_IF`、`REMOVE_CONDITIONALS_ORDER_ELSE`）、算術の入れ替え（`MATH`、`INCREMENTS`、`INVERT_NEGS`）、真偽値を返すメソッドの戻り値の入れ替え（`TRUE_RETURNS`、`FALSE_RETURNS`）である。
空、0、null への戻り値の差し替えと、void 呼び出しの削除は数えない。

対象は、コミット済み `HEAD` とベースの三点差分にある `src/main/java` の追加、変更、改名後の `.java` と、その `クラス名$*`（内部クラスと匿名クラス）である。テスト、テンプレート、JSON、JS、削除は入らない。0 件なら成功する。未コミットの変更は見ない。

閾値のプロパティ名は `mutationThreshold`、初期値は 100 である。HTML と XML は `target/pit-reports` の `index.html` と `mutations.xml` である。生き残った変異（`SURVIVED` と `NO_COVERAGE`）は、クラス、行、変異の種類で標準出力と CI のジョブサマリーに出る。

等価変異は、閾値を自分で下げず、その変異と理由を PR の説明に書いてリードに上げる。下げるかどうかはオーナーが決める。

## フォルダ

```
src/main/java/com/motothon/learning/
    LearningApplication.java
    controller/
    service/
    dto/
    lesson/
    entity/
    repository/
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
- repository は `JpaRepository` で、エンティティを保存し検索する（ToDo、口座など）
- entity は JPA のエンティティである。API の戻り値にはしない
- dto の型は record である
- exception は業務例外を置く。NicknameTakenException のほか、送金デモ用の TransferFailureException などがある

## レッスン

レッスンを足すときは、次の 3 つだけを足す。共通ファイルは編集しない。

- `Lesson` を実装した `@Component`
- `templates/lessons/{id}.html`。`body` に `th:data-lesson-id` を付け、`fragments/quiz :: quiz` と `fragments/sources :: sources` を `th:replace` する
- クイズを出すなら `quizzes/{id}.json`。ファイルが無いレッスンはクイズなし

`Lesson` は id、order、title、summary、`sourceClasses` を返す。id はケバブケースの `LessonId` である。

ページは `GET /lessons/{id}` である。ソースは `GET /api/lessons/{id}/sources` である。返すクラスは、そのレッスンの `sourceClasses` だけである。クイズのクラスは `sourceClasses` に入れない。

実行フォームは `lesson.js` が読む。`data-method` は GET、POST、PUT、DELETE。`data-path` の `{名前}` は、同じ名前の入力の値に置き換わる。`data-query="true"` の入力はクエリになる。`data-body="true"` の入力は、名前と値を JSON にまとめて `Content-Type: application/json` で送る。body の入力が無いときは body を付けない。

`data-body="true"` の入力は、`data-type` が無ければ文字列である。`data-type="number"` は、空ならそのフィールドを本文に入れない。前後の空白を除いても空でなく、`Number` が有限の数になる文字列は、その数にする。それ以外は文字列のまま送る。`data-type="boolean"` はチェックボックスで、オンなら true、オフなら false である。

`execute(form)` は、レッスンのページから呼んでよい公開関数である。`lesson.js` が submit をつなぐのは `#lesson-form` だけである。ほかのフォームは、ページ側で submit をつなぐ。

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

## エラー

既存のエンドポイントとレッスン3の 4xx は `application/json` で、`timestamp`、`status`、`error`、`message`、`path` を持つ。レッスン3の `@Valid` 違反もこの形で、`message` にフィールド名と理由が入る。

`application/problem+json` の ProblemDetail（`type`、`title`、`status`、`detail`、`instance`）を返すのはレッスン4の `NicknameController` だけである。`NicknameExceptionHandler` は `@RestControllerAdvice(assignableTypes = NicknameController.class)` である。検査エラーは 400、無い id は 404、同じ名前は 409 である。挨拶、クイズ、レッスン3、ToDo は上の JSON のままである。

## ToDo

メモリ DB の ToDo。再起動すると空に戻る。返す JSON は record の DTO で、フィールドは `id`、`title`、`done`、`createdAt` である。エンティティは返さない。

- `GET /api/todos` は一覧で、id の昇順。
- `GET /api/todos/{id}` は 1 件。
- `GET /api/todos/summary` は total、done、open の件数です。0 件のときは 3 つとも 0 です。エンティティは返しません。
- `POST /api/todos` の本文は `{"title":"..."}`。201、`Location`、作ったものの JSON を返す。
- `PUT /api/todos/{id}` の本文は `{"title":"..."}`。題名を変える。
- `PUT /api/todos/{id}/done` で完了にする。`DELETE /api/todos/{id}/done` で未完了に戻す。本文は無し。
- `DELETE /api/todos/{id}` は削除で、204 を返す。
- 無い id は 404。不正な title は 400。title は必須で、空と空白だけは拒否し、長さは 1〜100 文字。
- エラー JSON は `timestamp`、`status`、`error`、`message`、`path`。ProblemDetail は使わない。

レッスンの実行フォームは文字列の本文だけを使う。完了と未完了は本文の無い上の 2 つで切り替える。

## 送金（トランザクションレッスン）

メモリ DB の口座 A・B。起動時と `POST /api/transfers/reset` で A=1000 円、B=0 円。エンティティは返さない。

- `GET /api/transfers/accounts` は口座一覧（id 昇順）と残高の合計。
- `POST /api/transfers?mode=transactional|none|checked&amount={金額}&fail={true|false}` は A から B へ送金し、実行前後の残高・合計・失敗有無・例外情報・`transactionActiveDuringTransfer` を 200 で返す。失敗用例外だけコントローラで受け 200 に含める。金額や mode が不正なら 400。
- 金額は 1 以上かつ送金元残高以下。エラー JSON は ToDo と同形。

## 監査ログ（AOP レッスン）

会員ポイントはメモリ上。付与は 1〜1000。`POST /api/audit/reset` で記録とポイントを空にする。

- `GET /api/audit/logs` は監査ログを古い順に返す。
- `POST /api/audit/points?style=manual|aspect&actor=..&member=..&points=..` は付与し、結果 JSON を返す。範囲外の points と不正な style は 400。
- `POST /api/audit/points/via?call=self|proxy&actor=..&member=..&points=..` はアスペクト版の自己呼び出しとプロキシ経由を比べる。不正な call は 400。

## 秘密情報

秘密、トークン、パスワード、本物の接続文字列をリポジトリに置かない。
