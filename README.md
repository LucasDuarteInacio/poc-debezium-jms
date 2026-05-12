# POC — CDC PostgreSQL → JMS (Debezium e ActiveMQ embarcados)

Demonstração de **Change Data Capture** com **Debezium** rodando **dentro do mesmo processo** da aplicação Spring Boot, lendo o WAL do **PostgreSQL** (`pgoutput`) e publicando eventos em filas **JMS** via **ActiveMQ embarcado** (in-memory). Um **agendador** transfere mensagens periodicamente da fila “pendente” para a fila “liberada”.

> Para comandos concretos, inserts de teste e troubleshooting, veja **[COMO-TESTAR.md](./COMO-TESTAR.md)**.

---

## Fluxo ponta a ponta

```mermaid
flowchart LR
  subgraph docker ["Docker"]
    PG[(PostgreSQL 16\nwal_level=logical)]
  end

  subgraph app ["Aplicação Spring Boot (um único JVM)"]
    DEB[Debezium embarcado\nPostgresConnector + pgoutput]
    Q1[[PRODUCT.CDC.PENDING]]
    Q2[[PRODUCT.CDC.RELEASED]]
    AMQ[ActiveMQ embarcado\nin-memory]
    SCH[ProductQueueReleaseScheduler\n@Scheduled]
  end

  PG -->|replicação lógica / slot| DEB
  DEB -->|JSON envelope Debezium| Q1
  Q1 --> AMQ
  SCH -->|receiveAndConvert| Q1
  SCH -->|convertAndSend| Q2
  Q2 --> AMQ
```

1. **Infraestrutura de dados (fora da JVM, via Docker)**  
   O PostgreSQL sobe com `wal_level=logical` e scripts em `docker/postgres-init/` criam a tabela `public.products` e permissões adequadas ao usuário de replicação. Sem isso o Debezium não consegue criar slot nem consumir o WAL.

2. **Subida da aplicação**  
   Ao iniciar, o Spring Boot sobe o **ActiveMQ embarcado** (`spring.activemq.in-memory=true`) e o **DebeziumEngine** (se `app.debezium.enabled=true`). O conector grava **offsets** e **histórico de schema** em disco (`app.debezium.storage-directory`, por padrão `~/.debezium-poc-storage`).

3. **Snapshot inicial e CDC**  
   Com `snapshot.mode=initial`, o conector pode materializar o estado inicial da tabela monitorada; em seguida passa a emitir eventos de **create / update / delete** conforme as transações no PostgreSQL.

4. **Filtragem e publicação JMS**  
   `DebeziumPostgresProductToJms` recebe cada evento em JSON, confere se refere à tabela configurada (`app.debezium.table-include-list`, ex.: `public.products`) e envia o payload textual para a fila **`PRODUCT.CDC.PENDING`**.

5. **Janela “pendente” → “liberada”**  
   `ProductQueueReleaseScheduler` roda conforme `app.schedule.release-cron` (na POC padrão: **a cada 10 segundos**). Ele **esvazia** a fila pendente: para cada mensagem, lê o corpo, registra no log **operação, tabela e registro** (`after`/`before` do envelope Debezium) e reenvia o mesmo payload para **`PRODUCT.CDC.RELEASED`**.

6. **Observabilidade**  
   Não há consumidor de exemplo na fila `RELEASED`: o resultado visível na POC é o **log** da aplicação (CDC iniciado, mensagens liberadas, linhas do registro). As filas são **voláteis** (memória): ao encerrar o processo, o conteúdo some.

---

## Papéis dos principais artefatos

| Artefato | Papel |
|----------|--------|
| `DebeziumPostgresProductToJms` | Engine Debezium + roteamento CDC → `PRODUCT.CDC.PENDING` |
| `ProductQueueReleaseScheduler` | Cron → drena `PENDING` → `RELEASED` + log estruturado do registro |
| `docker-compose.yml` | Apenas PostgreSQL (porta 5432) |
| `docker/postgres-init/*.sql` | DDL `products`, `REPLICA IDENTITY`, papel de replicação |
| `application.properties` | Postgres, Debezium, filas JMS, cron, fuso |

---

## Stack

- Java **17**, Spring Boot **3.5.x**, Maven  
- **Debezium** embarcado (`debezium-embedded`, `debezium-connector-postgres`)  
- **Apache ActiveMQ** embarcado (`spring-boot-starter-activemq` + `activemq-broker`)  
- **PostgreSQL 16** com replicação lógica  

---

## Como rodar (resumo)

```bash
docker compose up -d
./mvnw spring-boot:run
```

Detalhes, limpeza de offsets e exemplos de `INSERT`/`UPDATE` estão em **[COMO-TESTAR.md](./COMO-TESTAR.md)**.
