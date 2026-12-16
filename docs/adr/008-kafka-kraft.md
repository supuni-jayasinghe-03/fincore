# ADR-008: Kafka KRaft Mode

## Context
Kafka historically required Apache ZooKeeper for metadata management. Starting with Kafka 3.5, ZooKeeper is deprecated in favor of KRaft (Kafka Raft), and it will be removed in Kafka 4.0.

## Decision
**KRaft mode** — Kafka manages its own metadata without ZooKeeper.

## Rationale
- **Reduced operational complexity** — one fewer system to deploy, monitor, and maintain
- **Faster startup** — KRaft eliminates the ZooKeeper handshake during broker startup
- **Future-proof** — ZooKeeper support is being removed. Starting with KRaft avoids a forced migration later
- **Better scaling** — KRaft supports more partitions per cluster than the ZooKeeper-based controller

## Consequences
- Must use Kafka 3.5+ (we use 3.8.1)
- Cluster ID must be a valid base64-encoded UUID
- Some older Kafka tooling and tutorials assume ZooKeeper — need to verify commands use `--bootstrap-server` not `--zookeeper`