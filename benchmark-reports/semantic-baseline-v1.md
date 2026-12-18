# Semantic Retrieval Baseline — V1

## 1. Benchmark Overview

- **Project:** Intelligent Incident and Knowledge Management System
- **Benchmark date:** December 18, 2026
- **Benchmark version:** V1
- **Retrieval strategy:** SEMANTIC_BASELINE
- **Objective:** Establish a reproducible semantic retrieval baseline before evaluating custom reranking, hybrid search and answer generation improvements.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Programming language | Java 21.0.9 |
| Application framework | Spring Boot 4.0.9 |
| AI framework | Spring AI |
| Embedding provider | Ollama |
| Embedding model | nomic-embed-text |
| Embedding dimensions | 768 |
| Database | PostgreSQL 17.11 |
| Vector extension | pgvector 0.8.7 |
| Similarity metric | Cosine distance |
| Evaluation framework | JUnit 5 and Mockito |
| Build tool | Maven 3.10.0 |

## 3. Benchmark Configuration

| Parameter | Value |
|---|---|
| Retrieval top K | 3 |
| Maximum cosine distance | 0.40 |
| Custom reranking | Not invoked |
| Hybrid search | Not invoked |
| LLM answer generation | Not invoked |
| Markdown chunk size | 1000 characters |
| Chunk overlap | 150 characters |
| Vector search | Exact nearest-neighbor search |

The baseline directly invokes SemanticSearchService through BaselineRetrievalSelector, independently of the production RagService reranking configuration.

## 4. Benchmark Corpus

The benchmark corpus consists of four Markdown incident-management runbooks.

| Document | Status |
|---|---|
| 01-payments-high-latency.md | COMPLETED |
| 02-auth-login-failures.md | COMPLETED |
| 03-postgres-replication-lag.md | COMPLETED |
| 04-aks-crashloopbackoff.md | COMPLETED |

### Corpus Statistics

| Metric | Count |
|---|---:|
| Total documents | 4 |
| Completed documents | 4 |
| Total chunks | 29 |
| Embedded chunks | 29 |
| Document metadata chunks | 4 |
| Searchable chunks | 25 |
| Distinct searchable document-section combinations | 24 |

Document metadata chunks are excluded from semantic retrieval.

The corpus and embedding configuration must remain unchanged during controlled reranking experiments.

## 5. Golden Evaluation Dataset

**Dataset:** golden-dataset-v1-2026-12-16.json

**Version:** 1.1-draft

| Dataset split | Questions | Execution status |
|---|---:|---|
| Regression | 10 | Completed |
| Development | 22 | Completed |
| Held-out | 15 | Reserved |
| Total | 47 | 32 evaluated |

### Evaluated Question Distribution

| Answerability | Regression | Development | Combined |
|---|---:|---:|---:|
| Answerable | 10 | 17 | 27 |
| Partially answerable | 0 | 3 | 3 |
| Unanswerable | 0 | 2 | 2 |
| Total | 10 | 22 | 32 |
| Retrieval quality applicable | 10 | 20 | 30 |

The held-out dataset is reserved for final evaluation and must not be used for weight optimization.

## 6. Retrieval Quality Results

| Metric | Regression | Development | Combined |
|---|---:|---:|---:|
| Mean Precision@3 | 70.00% | 60.00% | 63.33% |
| Mean Recall@3 | 73.33% | 66.67% | 68.89% |
| Mean Reciprocal Rank@3 | 0.5500 | 0.6417 | 0.6111 |
| Primary Section Accuracy@1 | 20.00% | 45.00% | 36.67% |
| Mean Document Coverage@3 | 100.00% | 97.50% | 98.33% |
| Mean Primary Section Coverage@3 | 100.00% | 85.00% | 90.00% |
| Mean Document Contamination Ratio | 0.00% | 3.33% | 2.22% |
| Mean Section Contamination Ratio | 30.00% | 40.00% | 36.67% |
| Document Contamination Rate | 0.00% | 10.00% | 6.67% |

Combined retrieval quality metrics are weighted by the number of applicable questions in each split.

Unanswerable questions are excluded from retrieval quality metrics but included in rejection evaluation.

## 7. Retrieval Selection Statistics

| Metric | Regression | Development | Combined |
|---|---:|---:|---:|
| Raw retrieved chunks | 30 | 66 | 96 |
| Selected chunks | 30 | 60 | 90 |
| Filtered chunks | 0 | 6 | 6 |

## 8. Rejection Evaluation

| Metric | Regression | Development | Combined |
|---|---:|---:|---:|
| Correct acceptances | 10 | 20 | 30 |
| False acceptances | 0 | 0 | 0 |
| Correct rejections | 0 | 2 | 2 |
| False rejections | 0 | 0 | 0 |
| Correct acceptance rate | 100% | 100% | 100% |
| False rejection rate | 0% | 0% | 0% |
| Correct rejection rate | N/A | 100% | 100% |
| False acceptance rate | N/A | 0% | 0% |
| Rejection decision accuracy | 100% | 100% | 100% |

The cosine distance threshold of 0.40 correctly accepted all evaluated answerable and partially answerable questions and rejected both evaluated unanswerable questions.

The small number of unanswerable questions limits the generalizability of these results.

## 9. Key Engineering Findings

### 9.1 Primary Section Ranking

The combined primary section accuracy at rank one is 36.67%, despite document coverage of 98.33%.

Semantic retrieval generally identifies the appropriate runbooks but frequently fails to prioritize the most actionable section.

This motivates evaluating intent-aware section reranking.

### 9.2 Section Contamination

The combined section contamination ratio is 36.67%.

Retrieving the correct document does not guarantee that every retrieved section is relevant to the question.

This motivates improving section-level scoring and final context selection.

### 9.3 Multi-Document Retrieval

Development questions involving multiple incidents expose incomplete document and primary section coverage.

Potential improvements include:

- Expanded retrieval candidate pools.
- Document-aware scoring.
- Document-aware context selection.
- Query decomposition for complex multi-intent questions.

These improvements require controlled evaluation.

### 9.4 Technical Keyword Retrieval

Keyword-oriented development questions demonstrate relatively low retrieval precision.

This motivates evaluating BM25 lexical retrieval and hybrid semantic-keyword retrieval in a subsequent implementation phase.

### 9.5 Partially Answerable Questions

All three evaluated partially answerable questions were correctly accepted.

However, retrieval acceptance does not establish that the language model can distinguish supported information from unsupported information.

Answer grounding and unsupported-information handling require separate generation evaluation.

## 10. Planned Reranking Experiments

| Experiment | Candidate K | Final K | Scoring strategy |
|---|---:|---:|---|
| Semantic baseline | 3 | 3 | Semantic similarity |
| Expanded semantic control | 10 | 3 | Semantic similarity |
| Section-only reranking | 10 | 3 | Semantic similarity + section boost |
| Document-only reranking | 10 | 3 | Semantic similarity + document boost |
| Combined reranking | 10 | 3 | Semantic similarity + document and section boosts |
| Optimized reranking | 10 | 3 | Tuned scoring weights |

### Experimental Controls

The following parameters must remain fixed during initial ablation experiments:

- Benchmark corpus.
- Golden evaluation dataset.
- Embedding model.
- Embedding dimensions.
- Chunking configuration.
- Maximum cosine distance.
- Final retrieval top K.
- Evaluation metric definitions.

The expanded semantic control isolates candidate-pool configuration from reranking effects. With exact distance-ordered retrieval and identical filtering, its final top-three results should match the original semantic baseline.

Weight optimization must use the development dataset. Regression questions should be used to detect regressions, while held-out questions remain reserved for final evaluation.

## 11. Reproduction Instructions

### Regression Benchmark

```bash
set -o pipefail

mvn test \
  -Dtest=RagRetrievalEvaluationTest#shouldExecuteRegressionBaseline \
  -Drag.ingestion.directory="$RAG_INGESTION_DIR" \
  2>&1 | tee benchmark-reports/semantic-baseline-regression-detailed.log
```

### Development Benchmark

```bash
set -o pipefail

mvn test \
  -Dtest=RagRetrievalEvaluationTest#shouldExecuteDevelopmentBaseline \
  -Drag.ingestion.directory="$RAG_INGESTION_DIR" \
  2>&1 | tee benchmark-reports/semantic-baseline-development-detailed.log
```

### Environment Prerequisites

- Java 21 and Maven configured.
- PostgreSQL and pgvector running.
- Ollama running with nomic-embed-text available.
- Benchmark corpus already ingested and embedded.
- DB_URL, DB_USERNAME, DB_PASSWORD and RAG_INGESTION_DIR environment variables configured.

Database credentials must not be committed to version control.

## 12. Benchmark Evidence

The following execution logs provide the underlying benchmark evidence:

- semantic-baseline-regression.log
- semantic-baseline-regression-detailed.log
- semantic-baseline-development-detailed.log

The detailed reports include benchmark configuration, dataset distribution, individual question evaluation, aggregate metrics and failure diagnostics.

## 13. Known Limitations and Technical Debt

- The benchmark corpus contains only four documents.
- Section-level relevance is a proxy for fact-level relevance.
- Only two unanswerable questions have been evaluated.
- Golden dataset labels remain draft and require further review.
- Retrieval latency is not measured independently.
- Generated answer accuracy, hallucination and grounding are not evaluated.
- Integration tests share the local database and require improved test isolation.
- Corpus and embedding checksums are not yet captured.
- Stored embedding model provenance is not independently verified.
- Mockito dynamic agent and Netty native DNS warnings remain outstanding.

A successful benchmark execution confirms that the evaluation framework completed successfully. It does not establish production readiness or satisfaction of retrieval quality thresholds.

## 14. Baseline Conclusion

The semantic retrieval baseline establishes a quantitative reference for subsequent retrieval optimization.

The primary improvement opportunities are:

1. Increase primary section ranking accuracy.
2. Increase precision and recall.
3. Reduce section-level contamination.
4. Improve multi-document and primary section coverage.
5. Preserve correct rejection behavior.
6. Avoid introducing unrelated documents into the selected context.

All future retrieval strategies must be evaluated against this baseline using consistent evaluation definitions and controlled experimental configurations.

**Baseline status:** Execution completed.

**Next implementation phase:** Externalize custom reranking weights and execute controlled ablation experiments.

**Verification note:** The consolidated metrics are based on the previously recorded regression and development benchmark summaries. Original detailed logs should be retained for independent verification.