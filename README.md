# Outsera Awards | 1.0.0

API REST de consulta aos intervalos entre prêmios consecutivos de produtores na categoria Pior Filme do Golden Raspberry Awards. Serviço independente, com Java 21, Spring Boot 3.5.8, JDBC, H2 em memória e Apache Commons CSV 1.14.1. A carga de dados acontece no startup. O profile local `test-data` habilita a substituição de massas por HTTP, restauração, Swagger (Springdoc 2.8.14) e console H2.

## Pré-requisitos

- JDK 21; Maven 3.9.x recomendado; acesso ao Maven Central na primeira execução.
- Git para publicar o código. Postman é opcional. Não é necessário instalar banco de dados.
- Verifique `java -version` e `mvn -version` (Java 21 em ambos).
- IntelliJ: File > Project Structure > SDK 21; Settings > Build Tools > Maven: Maven home Bundled ou instalação local, Importing JDK 21 e Runner JRE 21. Abra o `pom.xml` como projeto Maven e sincronize. O terminal usa JAVA_HOME/PATH, independentemente da configuração da IDE. No Windows, `where.exe java` identifica o executável prioritário. Coloque `%JAVA_HOME%\bin` antes dos caminhos de JDKs antigos no Path do sistema; feche e reabra a IDE. `UnsupportedClassVersionError` (65.0 versus 61.0) indica JAR Java 21 executado com Java 17; não requer mudança no POM.
- Use settings.xml sem mirrors corporativos para este projeto. Maven Central é o repositório padrão.

## Executar

Na raiz do projeto, onde está o `pom.xml`:

```powershell
mvn clean verify
mvn spring-boot:run
```

Em outro terminal, ou pelo navegador/Postman:

```powershell
curl.exe -i http://localhost:8080/api/awards/intervals
```

Resposta HTTP 200, `application/json`:

```json
{
  "min": [{"producer":"Joel Silver","interval":1,"previousWin":1990,"followingWin":1991}],
  "max": [{"producer":"Matthew Vaughn","interval":13,"previousWin":2002,"followingWin":2015}]
}
```

O CSV fornecido contém 206 filmes, 42 vencedores e 472 vínculos filme/produtor. A API calcula o resultado a partir do banco, sem constantes de resposta.

## Teste local com upload (sem reiniciar entre massas)

Encerre o processo anterior com Ctrl+C e execute:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=test-data"
```

O profile restringe o servidor a `127.0.0.1`, habilita upload/reset e documentação interativa; não há autenticação. Não exponha esse ambiente à rede nem altere o bind para acesso público. Use apenas uma instância local, com seu próprio H2. A API GET continua igual.

| Método | Rota | Body | Status |
| --- | --- | --- | --- |
| GET | `/api/awards/intervals` | nenhum | 200 |
| POST | `/api/movies/import` | multipart/form-data, parte `file` | 200, 400, 413, 415 |
| POST | `/api/movies/reset` | nenhum | 200 |

Importe `postman/Outsera.postman_collection.json` no Postman. Na coleção, `baseUrl` = `http://127.0.0.1:8080`. Nos passos 03, 05, 11 e 13, selecione novamente os arquivos locais `postman/teste-filmes.csv`, `postman/teste-invalido.csv`, `postman/teste-empates.csv` e `postman/teste-sem-intervalos.csv`, respectivamente (o Postman não incorpora os arquivos no JSON). Não defina manualmente o Content-Type multipart: o cliente gera o boundary. Execute os passos 01 a 16 na ordem, usando Send ou Collection Runner depois de configurar os arquivos. Consulte Test Results. O passo 05 espera HTTP 400; o passo 06 confirma que os dados alternativos foram preservados. Os passos 07/08 restauram e conferem a base original; 09/10 validam 404/405; 11/12 verificam empates em ambos os extremos; 13/14 verificam arrays vazios; 15/16 restauram e conferem a base original ao final. Se alterar a porta, ajuste `baseUrl`.

Também é possível executar manualmente:

```powershell
curl.exe -X POST -F "file=@postman/teste-filmes.csv" http://127.0.0.1:8080/api/movies/import
curl.exe http://127.0.0.1:8080/api/awards/intervals
curl.exe -X POST -F "file=@postman/teste-invalido.csv" http://127.0.0.1:8080/api/movies/import
curl.exe http://127.0.0.1:8080/api/awards/intervals
curl.exe -X POST http://127.0.0.1:8080/api/movies/reset
```

A carga alternativa tem 8 filmes e 7 vencedores. Retorno da importação: `{"message":"Importação realizada com sucesso","totalMovies":8,"totalWinners":7}`. O GET retorna Carlos (2000–2001) e Marcos (2015–2016) com intervalo 1, e Roberto (2000–2020) com intervalo 20. Veja `docs/expected-alternative-response.json`. O upload inválido retorna ProblemDetail HTTP 400 e não substitui a base. O reset sempre lê `classpath:Movielist.csv`, mesmo se a inicialização usou um arquivo externo. Retorno: `{"message":"Massa original restaurada","totalMovies":206,"totalWinners":42}` com o CSV fornecido.

### Massas adicionais

| Arquivo | Filmes / vencedores | Resultado esperado |
| --- | --- | --- |
| `teste-empates.csv` | 8 / 7 | min: Carlos (2000–2001) e Roberto (2010–2011), 1 ano; max: Carlos (2001–2020) e Marcos (1990–2009), 19 anos |
| `teste-sem-intervalos.csv` | 3 / 3 | `{"min":[],"max":[]}` |

A primeira massa também verifica ordenação cronológica, exclusão de indicados não vencedores e um produtor presente nos dois extremos. A segunda verifica ausência de pares, sem erro HTTP.

### Swagger e H2

Com `test-data` ativo:

- Swagger UI: http://127.0.0.1:8080/swagger-ui/index.html; OpenAPI JSON: http://127.0.0.1:8080/v3/api-docs. Expanda POST import, Try it out, escolha o CSV e Execute; em seguida execute GET e POST reset.
- H2 Console: http://127.0.0.1:8080/h2-console. Driver `org.h2.Driver`, URL `jdbc:h2:mem:awards`, usuário `sa`, senha vazia. Use a URL real se a configuração do banco tiver sido alterada. Use somente SELECT; alterações pelo console contornam o serviço.

```sql
SELECT COUNT(*) FROM movie;
SELECT COUNT(*) FROM movie WHERE winner = TRUE;
SELECT COUNT(*) FROM movie_producer;
SELECT mp.producer, m.release_year, m.title
FROM movie m JOIN movie_producer mp ON mp.movie_id = m.id
WHERE m.winner = TRUE ORDER BY mp.producer, m.release_year, m.id;
```

Sem profile, upload, reset, Swagger e console H2 não estão disponíveis. Para o desafio, o modo padrão de execução é suficiente.

## Empacotamento e CSV alternativo no startup

```powershell
mvn clean package
java -jar target/outsera-awards-1.0.0.jar
java -jar target/outsera-awards-1.0.0.jar --app.movies.csv=file:./postman/teste-filmes.csv
```

Execute apenas uma das duas linhas `java -jar` por vez. `APP_MOVIES_CSV` também pode configurar a origem; caminho absoluto no Windows: `'--app.movies.csv=file:C:/dados/meus filmes.csv'`. Preserve o arquivo original em `src/main/resources`. Para ativar o modo local com JAR: `java -jar target/outsera-awards-1.0.0.jar --spring.profiles.active=test-data`. Em Run Configuration do IntelliJ, use Active profiles `test-data` ou Program arguments `--spring.profiles.active=test-data`. Ao reiniciar, H2 perde a massa em memória e importa a origem configurada novamente.

## Formato do CSV e regras

- UTF-8 (BOM opcional), ponto e vírgula, cabeçalho `year;title;studios;producers;winner` (ordem flexível, cinco nomes exatos sem duplicidade). Aspas e linhas vazias aceitas.
- Ano inteiro positivo; título e produtor obrigatórios; estúdio pode ser vazio. `winner`: `yes` vencedor; `no` ou vazio não vencedor; sem distinção de caixa.
- Produtores separados por vírgula ou palavra `and`, inclusive `, and`. Removemos espaços nas extremidades e nomes repetidos na mesma linha, preservando grafia/caixa. Nomes ambíguos contendo literalmente `and` são interpretados pelo mesmo separador, pois o enunciado não define escape específico.
- Cada linha é um filme/premiação; linhas duplicadas são mantidas. Todos os filmes são armazenados, somente vencedores participam do cálculo.
- Compara pares consecutivos do mesmo produtor ordenados pelo ano, nunca todos os pares. Duas vitórias distintas no mesmo ano geram intervalo zero. Retorna todos os empates globais; um único par aparece nos dois arrays; sem pares, `{"min":[],"max":[]}`.
- CSV vazio ou inválido falha; cabeçalho válido sem filmes é aceito. No startup, falha impede inicialização bem-sucedida; no upload, HTTP 400 para dados inválidos. Erros inesperados de banco ou I/O fora do parser não são tratados como dados inválidos.
- Upload limitado a 10 MB, requisição 12 MB. O Spring MVC trata parte ausente (400), tipo de mídia inadequado (415) e limite de upload (413). Não há validação pela extensão: o conteúdo é validado pelo parser.

## Arquitetura e persistência

Um serviço Spring Boot, em camadas organizadas por funcionalidade. `MovieCsvImporter` é ApplicationRunner; `MovieImportController` recebe upload/reset; ambos chamam `MovieImportService.importCsv`. O serviço usa `TransactionTemplate` dentro de método sincronizado: o lock do singleton permanece até commit/rollback, evitando mistura entre duas importações no mesmo processo. A transação remove vínculos e filmes (DELETE, não TRUNCATE), lê e persiste cada registro, conta os dados e confirma a substituição. Exceções runtime provocam rollback; a consulta usa um único SELECT ordenado (H2 READ COMMITTED) e não lê alterações não confirmadas. Não há lock distribuído; o desenho pressupõe uma instância com banco próprio. O console H2 é ferramenta de inspeção, não caminho de escrita suportado.

`MovieRepository` usa JdbcTemplate, prepared statements, chaves geradas e batch de produtores. `movie` tem PK `id`, `release_year`, `title`, `studios`, `winner`; `movie_producer` tem PK composta `movie_id, producer` e FK para movie. `AwardIntervalService` percorre créditos vencedores ordenados e mantém apenas extremos/empates; SQL pode custar O(W log W) para ordenação; cálculo O(W), lista O(W), W = créditos vencedores.

```text
src/main/java/com/outsera/challenge/awards/
  AwardsApplication.java
  award/ AwardIntervalController, AwardIntervalService, AwardInterval, AwardIntervalsResponse
  movie/ MovieCsvImporter, MovieImportService, MovieImportController, MovieImportResponse,
         MovieRepository, WinningCredit
  exception/ InvalidCsvException, GlobalExceptionHandler
src/main/resources/ Movielist.csv, schema.sql, application.properties, application-test-data.properties
src/test/java/com/outsera/challenge/awards/
  OriginalDatasetIntegrationTest.java
  AlternativeDatasetIntegrationTest.java
  MovieImportIntegrationTest.java
postman/ Outsera.postman_collection.json, teste-filmes.csv, teste-invalido.csv,
         teste-empates.csv, teste-sem-intervalos.csv
docs/ AI_USAGE.md, expected-response.json, expected-alternative-response.json
```

## Testes de integração

```powershell
mvn clean verify
mvn "-Dtest=OriginalDatasetIntegrationTest" test
mvn "-Dtest=AlternativeDatasetIntegrationTest" test
mvn "-Dtest=MovieImportIntegrationTest" test
```

24 métodos `@Test` (4 + 8 + 12), somente integração: servidores HTTP reais em portas aleatórias, H2, contexto Spring e CSVs reais/sintéticos; sem mocks. As bases de teste são independentes. O teste do upload restaura a fixture antes de cada cenário. Resultado efetivamente obtido em 07/12/2026, no ambiente local do candidato (Java 21.0.2):

```text
Tests run: 24, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
Total time: 16.001 s
```

Os relatórios Surefire do projeto confirmam 4 + 8 + 12 testes aprovados; o JAR foi gerado. Consulte `target/surefire-reports/` após executar a suíte. Logs de erro em testes de startup inválido são esperados se o teste for aprovado. A Collection ampliada contém 16 requisições. O fluxo equivalente foi validado com chamadas HTTP reais ao JAR do projeto, incluindo os códigos de status e os JSONs esperados; falta executar a coleção no aplicativo Postman.

## Publicação Git

A versão do POM é 1.0.0. Antes de publicar, revise `git status`, `git ls-files` e `git log --oneline`; não inclua `target/`, `.idea/`, configurações locais, credenciais ou logs. O `.gitignore` não retira arquivos já rastreados. Execute novamente `mvn clean verify`. Se o projeto ainda não possui repositório Git, inicialize-o assim:

```powershell
git init -b main
git add README.md .gitignore pom.xml docs postman src
git commit -m "Implementa API de intervalos e gestao de massas"
git remote add origin https://github.com/SEU-USUARIO/outsera-awards.git
git push -u origin main
```

Crie antes um repositório remoto vazio e substitua a URL. Se já existir um repositório Git, não reinicialize nem descarte o histórico: revise-o, adicione os arquivos alterados, faça commit e configure o remoto existente se necessário. A publicação remota exige suas credenciais e não foi realizada. Revise o código e execute os testes antes de entregar.

O registro real da assistência por IA está em [docs/AI_USAGE.md](docs/AI_USAGE.md).

Referência de compatibilidade Springdoc: https://springdoc.org/v2/ e https://central.sonatype.com/artifact/org.springdoc/springdoc-openapi-starter-webmvc-ui/2.8.14.
