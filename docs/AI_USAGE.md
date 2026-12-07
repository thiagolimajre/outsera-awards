# Registro de utilização de IA

**Período:** 07/12/2026.  
**Ferramenta:** ChatGPT (família GPT-6.2), em chat com ferramentas de análise e geração de arquivos.

## Prompt consolidado de implementação


> Analise o enunciado da avaliação e o CSV disponibilizado. Implemente uma API REST utilizando Java 21, Spring Boot, Maven, Spring JDBC, H2 em memória e Apache Commons CSV, seguindo os requisitos do desafio e o nível 2 de maturidade de Richardson.
>
> Organize o projeto em camadas e por funcionalidade, aplicando SOLID e Clean Code de forma pragmática. Importe o CSV na inicialização, permitindo configurar uma fonte externa. Calcule os menores e maiores intervalos entre vitórias consecutivas dos produtores, considerando múltiplos produtores, empates, dados desordenados, vitórias no mesmo ano e ausência de intervalos. Priorize consultas eficientes e processamento linear dos registros ordenados, sem resultados fixos no código.
>
> Disponibilize importação de CSV via POST multipart e restauração da massa original em um profile local `test-data`, com controle transacional, rollback, concorrência e tratamento centralizado de exceções com ProblemDetail. Inclua Swagger/OpenAPI e uma Collection Postman para validação com diferentes massas.
>
> Implemente exclusivamente testes de integração com JUnit 5, contexto real do Spring Boot, HTTP e H2, sem mocks. Cubra as regras de negócio, validação do CSV, rollback, concorrência e isolamento dos profiles.
>
> Revise a implementação, execute `mvn clean verify` e valide o JAR executável. Entregue o código-fonte completo, README com instruções de execução e testes, registro de uso de IA e configuração para versionamento Git. Documente as decisões técnicas e os resultados efetivamente obtidos, evitando overengineering.

Arquivos de referência: `Avaliação Outsera - Back-End.pdf` e `Movielist.csv`.

## Atividades realizadas na interação

| Etapa | Uso efetivo do agente                                                                        | Resultado |
| --- |----------------------------------------------------------------------------------------------| --- |
| Análise | Leitura do enunciado, análise da estrutura e dos dados do CSV                                | Identificação dos requisitos, cenários não especificados e resultados de referência |
| Arquitetura | Definição da stack, modelagem relacional e separação de responsabilidades                    | API REST autônoma em camadas, duas tabelas e três endpoints de negócio, sendo dois restritos ao profile `test-data` |
| Implementação | Geração e evolução do código Java, SQL, configuração Maven e recursos                        | Aplicação Spring Boot com H2 em memória, carga inicial e importação dinâmica de CSV |
| Regra de negócio | Definição do cálculo de intervalos consecutivos e tratamento de empates                      | Consulta ordenada dos créditos vencedores e processamento linear em Java, sem resultados fixos |
| Integridade dos dados | Implementação de validação do CSV, transações, rollback e controle de concorrência           | Substituição atômica da massa e preservação dos dados anteriores em caso de falha |
| Testes | Elaboração de testes de integração HTTP/BD, massas sintéticas e resultados esperados         | Evolução de 11 para 24 testes de integração, sem mocks |
| Verificação | Cálculo independente em Python sobre o CSV, análise sintática Java e conferência de XML/JSON | Resultados de referência confirmados; execução Maven inicialmente indisponível no ambiente do agente |
| Troubleshooting | Orientação para corrigir o `settings.xml`, o JDK utilizado pelo Maven, `JAVA_HOME` e `Path`  | Ambiente local ajustado para Java 21 e acesso ao Maven Central |
| Revisão técnica | Inspeção dos fontes, consultas SQL, dependências declaradas, testes e relatórios Surefire    | Revisão de arquitetura, desempenho e consistência; manutenção do código Java aprovado |
| Validação HTTP | Execução do JAR fornecido e reprodução das requisições da coleção                            | 16 chamadas HTTP conferidas, incluindo importação, rollback, empates e restauração |
| Documentação | Geração e atualização do README, registro de IA e Collection Postman                         | Instruções reproduzíveis, decisões técnicas registradas e coleção com 16 requisições |

## Decisões e interações posteriores

A solicitação inicial foi a análise dos documentos, a elaboração da arquitetura, a implementação, a documentação detalhada em PDF e as orientações de teste. Em seguida, o desenvolvedor solicitou avaliar a arquitetura de microserviços, viabilizar testes com massas alternativas pelo Postman e consolidar a evolução como versão inicial 1.0.0.

A solução manteve uma única unidade de implantação e o GET exclusivamente para consulta. A importação via POST multipart e a restauração foram isoladas no profile local `test-data`. A substituição da massa utiliza `TransactionTemplate` e sincronização até a conclusão da transação. Também foram incluídos Swagger/OpenAPI e tratamento de erros com `ProblemDetail`.

## Validação da implementação

Em 07/12/2026, o desenvolvedor executou `mvn clean verify` localmente. O print do terminal e os relatórios Surefire fornecidos confirmam:

| Indicador | Resultado |
| --- | --- |
| Java | 21.0.2 |
| Testes de integração executados | 24 |
| Falhas | 0 |
| Erros | 0 |
| Ignorados | 0 |
| Tempo total do build | 16,001 s |
| Resultado | BUILD SUCCESS |

A execução local confirmou a geração do JAR executável, a carga original de 206 filmes (42 vencedores), o retorno esperado da API, a consulta ao H2 e a restauração da massa original. Na revisão posterior, o agente também executou o JAR fornecido e reproduziu as 16 chamadas HTTP da coleção ampliada. Essa verificação não equivale à execução dos scripts no aplicativo Postman.

## Participação do desenvolvedor e uso de IA

O código, os testes e a documentação foram produzidos com assistência substancial de IA. O desenvolvedor definiu e aprovou o escopo da evolução, configurou o ambiente, executou a aplicação e os testes de integração, apresentou evidências dos resultados e disponibilizou o projeto para revisão técnica. O registro distingue a geração assistida, as verificações do agente e as validações locais efetivamente comprovadas, sem atribuir autoria manual ou resultados não verificados.
