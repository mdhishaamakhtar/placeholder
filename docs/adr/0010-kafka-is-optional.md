# 0010. Kafka is optional, and the live site runs without it

## Problem

The live site is a demonstration: one app server, a handful of visits a day. It was running the same pieces as the design ([0003](0003-kafka-for-clicks.md)), which meant a Kafka broker carrying a few clicks a day. On a host that bills for memory in use, that broker held about 510 MB at rest, more than the app, Postgres and Redis put together, and was half of the monthly bill.

The design is for a site with many servers and a lot of traffic. The live site isn't one, and paying for a broker doesn't make it one. But the benchmarks, the failure experiments and the design itself all need Kafka to stay a first-class way to run.

## Options

- **Keep the broker and shrink it.** A smaller heap gets a single broker to roughly 300 MB. Still the largest thing running, for no traffic.
- **Go back to a Redis Stream.** Redis is already running, but the hand-written producer and consumer that [0003](0003-kafka-for-clicks.md) replaced would have to come back and be maintained next to the Kafka ones.
- **Queue clicks in Postgres.** Durable without a broker, but it puts a database write back on the redirect, which is the one thing [0003](0003-kafka-for-clicks.md) exists to avoid.
- **Queue clicks in the server's memory.** This is the "buffer in each server, flush to Postgres" option that [0003](0003-kafka-for-clicks.md) rejected, for reasons that hold at scale: a crash loses what was buffered, and a long Postgres outage either loses clicks or grows the buffer. For one small server those are small, bounded losses.

## Decision

The click pipeline has two interchangeable carriers behind one interface, `ClickLog`, chosen by configuration the same way Redis is: leave `KAFKA_BOOTSTRAP_SERVERS` empty and the server runs without Kafka.

- **`KafkaClickLog`** is everything in [0003](0003-kafka-for-clicks.md), unchanged. The local stack, the benchmarks and the failure experiments run on it.
- **`InProcessClickLog`** is a bounded queue (50,000 clicks, about 10 MB) and one coroutine that writes to Postgres. A redirect puts the click on the queue and returns, so the write is still off the request. A batch is whatever arrived while the previous one was being written: an idle server counts a click at once, a busy one batches by itself, and there is no linger timer to get wrong (the bug that cost the Redis Stream version 185,048 clicks). While Postgres is down the batch is retried with backoff and clicks wait in the queue; once the queue is full, new clicks are dropped and counted. Stopping the server writes what is still waiting before it exits.

Both hand batches to the same code (`ClickIngest`), so what makes counting exact doesn't depend on the carrier: every click has an id, Postgres skips ids it has already counted ([0004](0004-exactly-once-counting.md)), and a click that can never be counted is set aside so the ones behind it aren't stalled ([0009](0009-dead-letter-topic.md)).

The live site runs `InProcessClickLog`.

## Consequences

- The live site no longer runs a broker, and no longer demonstrates one. Everything this repository claims about Kafka comes from the local stack, where it is measured; the README says which is which.
- Without Kafka, clicks waiting in memory are lost if the process is killed outright (a deploy or a restart drains them first). On an idle server that is nothing; under load it is the batch being written and whatever arrived behind it; during a Postgres outage it is everything that arrived since.
- Without Kafka there is no log to replay rollups from, and no dead-letter topic: a click that can never be counted is logged with the reason and counted in `clicks_dropped_total{reason="poison"}`, but not kept.
- More than one server can run without Kafka and still count correctly, since each writes its own clicks and ingest locks rollup rows in a fixed order. They would contend for a hot link's row, which Kafka's partitioning by link avoids. Past one server, use Kafka.
- Two carriers to keep working. The tests that don't depend on Kafka's own behaviour (end-to-end counting, a poisoned row) run against both, and the in-process one has its own for a full queue and for stopping with clicks waiting.
- **Revisit when** the live site gets real traffic or a second server: set `KAFKA_BOOTSTRAP_SERVERS` and it is back on the design in [0003](0003-kafka-for-clicks.md), with no code change.
