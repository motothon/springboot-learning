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
src/main/resources/templates/index.html
src/main/resources/templates/lessons/
src/main/resources/templates/fragments/
src/test/java/com/motothon/learning/controller/
src/test/java/com/motothon/learning/service/
src/test/java/com/motothon/fixtures/
.github/workflows/ci.yml
```

## レイヤ

- controller は薄く、コンストラクタ注入を使う
- service が振る舞いを持つ
- repository は永続化用で、空である
- dto の型は record である
- exception はエラー型用で、空である

## レッスン

レッスンを足すときは、`Lesson` を実装した `@Component` を 1 つ足す。`templates/lessons/{id}.html` も足す。カタログ、`HomeController`、`LessonPageController`、`LessonSourceController` は編集しない。

`Lesson` は id、order、title、summary、`sourceClasses` を返す。id はケバブケースの `LessonId` である。

ページは `GET /lessons/{id}` である。ソースは `GET /api/lessons/{id}/sources` である。返すクラスは、そのレッスンの `sourceClasses` だけである。

実行フォームは `lesson.js` が読む。`data-method` は GET、POST、PUT、DELETE。`data-path` の `{名前}` は、同じ名前の入力の値に置き換わる。`data-query="true"` の入力はクエリになる。`data-body="true"` の入力は、名前と値を JSON にまとめて `Content-Type: application/json` で送る。body の入力が無いときは body を付けない。

クイズの枠は `fragments/quiz.html` の `section#quiz` である。レッスンを足すとき、この枠にクイズの中身は置かない。

## 秘密情報

秘密、トークン、パスワード、本物の接続文字列をリポジトリに置かない。
