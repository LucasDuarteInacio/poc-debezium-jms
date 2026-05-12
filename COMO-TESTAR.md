# Como testar a POC e ver o resultado

Esta aplicação roda **Debezium embarcado** (CDC PostgreSQL) e **ActiveMQ embarcado** (filas in-memory) no mesmo processo Java. O banco **PostgreSQL** sobe via Docker com replicação lógica (`wal_level=logical`).

## O que acontece no fluxo

1. **CDC:** alterações na tabela `public.products` geram eventos JSON; o componente Debezium envia cada evento para a fila JMS **`PRODUCT.CDC.PENDING`**.
2. **Agendador:** a cada **10 segundos** (cron `0/10 * * * * ?` em `application.properties`), o scheduler lê todas as mensagens da fila pendente e reenvia para **`PRODUCT.CDC.RELEASED`** (uma a uma, até esvaziar a pendente).

Não há consumidor de exemplo na fila `RELEASED` neste projeto: o “resultado” visível é o **log da aplicação** (e o efeito nas filas em memória, que some ao encerrar o processo).

---

## Pré-requisitos

- **Docker** e Docker Compose  
- **Java 17** e **Maven** (ou use `./mvnw` na raiz do projeto)

---

## Passo 1 — Subir o PostgreSQL

Na raiz do repositório:

```bash
docker compose up -d
```

Verifique se o container está de pé e a porta **5432** está livre no host:

```bash
docker compose ps
```

**Primeira vez vs. banco já existente:** se você mudou o schema ou o slot do Debezium e algo falhar ao conectar, pode ser volume antigo. Nesse caso:

```bash
docker compose down -v
docker compose up -d
```

---

## Passo 2 — (Recomendado) Estado limpo do Debezium

O conector grava **offsets** e **histórico de schema** em disco (padrão: `~/.debezium-poc-storage`). Para um teste reproduzível após mudanças fortes no banco ou na primeira execução “do zero”, apague essa pasta **com a aplicação parada**:

```bash
rm -rf ~/.debezium-poc-storage
```

---

## Passo 3 — Subir a aplicação

```bash
./mvnw spring-boot:run
```

(ou `mvn spring-boot-run` se Preferir Maven instalado globalmente.)

Na subida, você deve ver no log algo indicando que o **Debezium (PostgreSQL)** foi iniciado, por exemplo mensagem com `Debezium embarcado (PostgreSQL) iniciado` e o nome da fila pendente.

Se o Postgres não estiver acessível em `localhost:5432`, ajuste em `src/main/resources/application.properties`:

- `app.debezium.postgres-hostname`
- `app.debezium.postgres-port`

---

## Passo 4 — Gerar eventos CDC (mudanças no banco)

Abra um shell no Postgres e altere a tabela `products` (criada pelo script em `docker/postgres-init`):

```bash
docker exec -i poc-postgres psql -U debezium -d inventory -c \
  "INSERT INTO public.products (name, description, price) VALUES ('Teste CDC', 'POC', 19.99);"
```

Atualize ou delete para gerar outros tipos de evento:

```bash
docker exec -i poc-postgres psql -U debezium -d inventory -c \
  "UPDATE public.products SET price = 29.99 WHERE name = 'Teste CDC';"
```

---

## Passo 5 — Como ver o resultado

### A) Log da aplicação (CDC → fila pendente)

O código trata erros de parse no handler do Debezium com log `ERROR`; em operação normal você confirma o fluxo pelos logs que **não** aparecem como falha e pela sequência: subiu o engine → você fez `INSERT`/`UPDATE` → (opcional) pode aumentar temporariamente o nível de log para `DEBUG` de pacotes JMS/Debezium se precisar de mais detalhe.

Em caso de problema, procure no log:

- Falhas de conexão ao Postgres  
- Erros do conector ou do slot de replicação (`slot.name` em `application.properties`)

### B) Liberação periódica → fila `PRODUCT.CDC.RELEASED`

A cada **10 segundos**, se houver mensagens na pendente, o scheduler registra algo como:

`Liberação agendada: N mensagens de PRODUCT.CDC.PENDING → PRODUCT.CDC.RELEASED`

**Outro intervalo ou horário fixo:** ajuste `app.schedule.release-cron` (cron de 6 campos no Spring: segundo, minuto, hora, dia do mês, mês, dia da semana). Exemplo diário às 17:00 em `America/Sao_Paulo`: `0 0 17 * * ?`

---

## Teste rápido só da aplicação (sem Postgres / sem CDC)

Os testes unitários de contexto Spring desligam o Debezium (`app.debezium.enabled=false` em `src/test/resources/application.properties`) e usam ActiveMQ embarcado:

```bash
./mvnw test
```

Isso valida que o contexto sobe; **não** valida CDC de ponta a ponta.

---

## Resumo dos artefatos úteis

| O quê | Onde |
|--------|------|
| Config Debezium / JMS / cron | `src/main/resources/application.properties` |
| DDL inicial + replicação | `docker/postgres-init/01-inventory-products.sql` |
| Docker | `docker-compose.yml` |
| Offsets / schema history (disco) | `app.debezium.storage-directory` (padrão `~/.debezium-poc-storage`) |

---

## Problemas comuns

- **Porta 5432 em uso:** pare outro Postgres ou mapeie outra porta no `docker-compose.yml` e ajuste `app.debezium.postgres-port`.  
- **Slot de replicação já existente com outro conector:** mude `app.debezium.slot-name` ou remova o slot no Postgres (somente em ambiente de dev).  
- **Mensagens “somem”:** as filas são **in-memory**; ao parar a JVM, o conteúdo das filas some — isso é esperado nesta POC.
