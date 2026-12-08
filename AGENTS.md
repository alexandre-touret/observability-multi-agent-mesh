# Directives d'Exécution et Spécifications du Projet (AGENTS.md)

Ce document constitue le **harnais d'exécution (Agent Harness)** et le référentiel d'architecture pour tout agent IA (et développeur) intervenant sur le dépôt `observability-multi-agent-mesh`.
Toute modification, création de code ou ajout d'infrastructure **doit obligatoirement** se conformer aux règles et contraintes énoncées ci-dessous.

---

## 1. 🎯 Vision & Objectifs Métier

### Cellule de Crise DevOps / SRE Automatisée (Incident Response Mesh)
L'objectif du projet est de concevoir un système multi-agents autonome capable de :
1. **Détecter** une dégradation ou panne en production à partir de logs et métriques simulés.
2. **Diagnostiquer** la cause racine (Root Cause Analysis - RCA) en corrélant stacktraces et métriques via LLM (LangChain4j avec Google Gemini).
3. **Produire et tester** un correctif de code source sur un dépôt Git local dans un conteneur d'exécution isolé.
4. **Valider** l'intervention avec approbation humaine (**Human-in-the-Loop - HITL**) avant déploiement.

### Cycle de Vie A2A (Agent-to-Agent Protocol)
Le projet démontre l'orchestration multi-agents via le protocole A2A et ses transitions d'état formelles :
```
[SUBMITTED] ──▶ [WORKING] ──▶ [INPUT_REQUIRED] ──▶ [COMPLETED]
     │              │                  │
     ▼              ▼                  ▼
  [FAILED]       [FAILED]          [REJECTED]
```
- **`SUBMITTED`** : Incident détecté par l'agent Sentinelle, tâche A2A créée et mise en file.
- **`WORKING`** : Diagnostic en cours puis génération et validation unitaire du patch.
- **`INPUT_REQUIRED`** : Tâche suspendue en attente de validation humaine (revue du diff Git et des rapports de tests).
- **`COMPLETED`** : Patch validé par l'humain et poussé / fusionné.
- **`REJECTED` / `FAILED`** : Refus humain ou échec d'exécution/non-régression.

---

## 2. 🤖 Rôles et Responsabilités des Agents

Le système est articulé autour de 3 modules applicatifs autonomes et d'un environnement d'infrastructure :

| Agent / Module | Rôle & Responsabilités | Technologies Clés |
| :--- | :--- | :--- |
| **`agent-sentinel`** | Ingestion & surveillance du flux de logs/métriques simulé. Détection d'anomalies, création et initialisation des tâches A2A (`SUBMITTED`). | Quarkus, REST Reactive, Scheduler / Event-driven |
| **`agent-diagnostic`** | Analyse d'observabilité. Interrogation de Prometheus/Loki, analyse sémantique des stacktraces Java via LLM pour identifier la cause racine (`WORKING`). | Quarkus, LangChain4j (Google Gemini), REST |
| **`agent-remediation`** | Inspection du dépôt Git local, génération du patch de code, exécution des tests unitaires dans un conteneur éphémère. Exposition de la porte HITL (`INPUT_REQUIRED` -> `COMPLETED`). | Quarkus, LangChain4j (Google Gemini), JGit / CLI Git, Docker/Testcontainers |

---

## 3. 📁 Structure du Dépôt & Organisation des Modules

Le dépôt adopte une structure modulaire stricte :

```
observability-multi-agent-mesh/
├── AGENTS.md                          # Harnais d'instructions pour agents IA
├── pom.xml                            # POM racine (gestion des versions & modules)
├── infrastructure/                    # Stack d'observabilité & environnement local
│   ├── docker-compose.yml             # Grafana, Loki, Prometheus, Git server léger
│   ├── grafana/                       # Dashboards et datasources provisionnés
│   ├── prometheus/                    # Configuration du scraping
│   └── mock-target-app/               # Application cible cobaye (subissant la panne)
├── agent-sentinel/                    # Module Java Quarkus - Détection & alerting
│   ├── pom.xml
│   └── src/
├── agent-diagnostic/                  # Module Java Quarkus - Analyse RCA & LangChain4j (Gemini)
│   ├── pom.xml
│   └── src/
└── agent-remediation/                 # Module Java Quarkus - Patching Git, sandbox & HITL (Gemini)
    ├── pom.xml
    └── src/
```

---

## 4. 🏗 Architecture Hexagonale & Règles Onion (Obligatoire)

Chaque module Java (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`) applique **strictement** l'architecture hexagonale (Ports & Adaptateurs), basée sur le modèle de référence [feature-flag-workshop](https://github.com/alexandre-touret/feature-flag-workshop).

### 4.1. Découpage en Couches et Packages
Pour chaque agent sous le package racine `info.touret.observabilityagent.<agent>` (ex. `info.touret.observabilityagent.sentinel`, `info.touret.observabilityagent.diagnostic`, `info.touret.observabilityagent.remediation`) :

```
info.touret.observabilityagent.<agent>/
├── domain/                            # CŒUR MÉTIER PUR (Zéro dépendance framework)
│   ├── model/                         # Entités, Value Objects, Records, Enums, Sealed interfaces
│   ├── service/                       # Services de domaine (règles métier, invariants)
│   ├── port/
│   │   ├── inbound/                   # Ports entrants (Cas d'utilisation / Use Cases)
│   │   └── outbound/                  # Ports sortants (SPI : passerelles, clients externes, repos)
│   └── exception/                     # Exceptions et erreurs métier pures
├── application/                       # ORCHESTRATION APPLICATION
│   └── usecase/                       # Implémentations des ports entrants
└── infrastructure/                    # ADAPTATEURS & FRAMEWORK (Quarkus)
    ├── adapter/
    │   ├── inbound/
    │   │   ├── rest/                  # Endpoints REST (Quarkus REST / RESTEasy Reactive)
    │   │   │   ├── dto/               # DTOs HTTP (Records)
    │   │   │   └── mapper/            # MapStruct DTO <-> Domain
    │   │   └── a2a/                   # Réception d'événements et tâches A2A
    │   └── outbound/
    │       ├── a2a/                   # Client HTTP / A2A sortant
    │       ├── llm/                   # Adaptateur LangChain4j (Google Gemini)
    │       ├── metrics/               # Adaptateur Prometheus / Loki
    │       ├── git/                   # Adaptateur manipulation Git
    │       └── persistence/           # Repositories Panache / Base de données si applicable
    └── configuration/                 # Beans CDI, producteurs, configurations Quarkus
```

### 4.2. Règles d'Isolation Absolues
1. **Domaine Pur (`domain`)** :
   - **INTERDICTION TOTALE** d'importer : `jakarta.*`, `io.quarkus.*`, `org.hibernate.*`, `com.fasterxml.jackson.*`.
   - Seuls autorisés : bibliothèques standards Java (`java.*`) et logging abstrait (`org.slf4j.*`).
   - Aucune dépendance vers `application` ou `infrastructure`.
2. **Application (`application`)** :
   - Dépend uniquement de `domain`.
   - **INTERDICTION** de dépendre de `infrastructure`.
3. **Infrastructure (`infrastructure`)** :
   - Implémente les ports sortants (`domain.port.outbound`) et appelle les ports entrants (`domain.port.inbound`).
   - Isole tous les frameworks (Quarkus, Panache, LangChain4j, JAX-RS, MapStruct).
4. **Modélisation du Domaine** :
   - Utiliser des `record` pour les Value Objects et DTOs.
   - Les entités du domaine ne doivent jamais être anémiques : elles encapsulent leurs règles de validation et comportements.
   - Modéliser les statuts et erreurs métier par des interfaces et classes scellées (`sealed interface / permits`).

---

## 5. 🛡 Validation Automatisée par ArchUnit

Chaque module **doit** inclure un test d'architecture ArchUnit validant le respect de l'architecture en oignon.

### Modèle ArchUnit de Référence (`ArchitectureTest.java`)
```java
package info.touret.observabilityagent.<agent>;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;

@AnalyzeClasses(packages = {
        ArchitectureTest.APPLICATION_ROOT_PACKAGE,
        ArchitectureTest.DOMAIN_ROOT_PACKAGE,
        ArchitectureTest.INFRASTRUCTURE_ROOT_PACKAGE
}, importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureTest {

    public static final String DOMAIN_ROOT_PACKAGE = "info.touret.observabilityagent.<agent>.domain";
    public static final String APPLICATION_ROOT_PACKAGE = "info.touret.observabilityagent.<agent>.application";
    public static final String INFRASTRUCTURE_ROOT_PACKAGE = "info.touret.observabilityagent.<agent>.infrastructure";

    @ArchTest
    public static final ArchRule should_respect_onion_architecture =
            onionArchitecture()
                    .domainModels("..domain.model..")
                    .domainServices("..domain.(service|port|exception)..")
                    .applicationServices("..application..")
                    .adapter("rest", "..infrastructure.adapter.inbound.rest..")
                    .adapter("a2a", "..infrastructure.adapter.(inbound|outbound).a2a..")
                    .adapter("llm", "..infrastructure.adapter.outbound.llm..")
                    .adapter("metrics", "..infrastructure.adapter.outbound.metrics..")
                    .adapter("git", "..infrastructure.adapter.outbound.git..")
                    .adapter("persistence", "..infrastructure.adapter.outbound.persistence..")
                    .ensureAllClassesAreContainedInArchitecture();

    @ArchTest
    public static final ArchRule domain_should_not_depend_on_jakarta =
            noClasses().that().resideInAPackage(DOMAIN_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage("jakarta..");

    @ArchTest
    public static final ArchRule domain_should_have_no_external_dependency =
            classes().that().resideInAPackage(DOMAIN_ROOT_PACKAGE + "..")
                    .should().onlyAccessClassesThat()
                    .resideInAnyPackage(DOMAIN_ROOT_PACKAGE + "..", "java..", "org.slf4j..");

    @ArchTest
    public static final ArchRule application_layer_should_not_depend_on_infrastructure =
            noClasses().that().resideInAPackage(APPLICATION_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + "..");

    @ArchTest
    public static final ArchRule infrastructure_layer_should_not_depend_on_application_internals =
            noClasses().that().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage(APPLICATION_ROOT_PACKAGE + ".usecase..");
}
```

---

## 6. ☕ Standards Techniques & Bonnes Pratiques

### Java 25
1. **Records & Immutabilité** : Utiliser `record` par défaut pour tous les Value Objects, DTOs REST, messages A2A et contextes d'exécution.
2. **Pattern Matching** : Employer systématiquement le pattern matching (`switch` exhaustif sur `sealed interface` sans `default` superflu, et `instanceof` avec variable liée).
3. **Sealed Types** : Modéliser les états A2A (`TaskStatus`), les types d'incidents et les résultats d'opérations (`Result<T, E>`).
4. **Virtual Threads (Loom)** : Pour toute opération I/O bloquante dans les adaptateurs REST ou clients A2A, exploiter `@RunOnVirtualThread`.
5. **Unnamed Variables** : Utiliser `_` pour les variables de boucles ou exceptions intentionnellement ignorées.

### Quarkus & Frameworks
1. **Injection de Dépendances (ArC)** :
   - Injection **exclusivement par constructeur** (jamais de `@Inject` sur des champs privés).
   - `@ApplicationScoped` pour les services et adaptateurs sans état.
2. **Mapping d'Objets (MapStruct)** :
   - Configuration `componentModel = "jakarta-cdi"`.
   - Ne **jamais** mélanger les modèles de couches différentes :
     - `DTO REST` <── MapStruct ──> `Modèle Domaine`
     - `Modèle Domaine` <── MapStruct ──> `Entité Persistance / Client HTTP`
3. **Gestion des Erreurs HTTP** :
   - Utiliser `quarkus-resteasy-problem` pour retourner des réponses conformes à la RFC-7807 (Problem Details).
   - Mapper les exceptions du domaine vers des codes HTTP appropriés au niveau de l'adaptateur REST.

### Intégration LLM : LangChain4j & Google Gemini
1. **Extension Quarkus & Authentification Google Cloud** :
   - Dépendance officielle : `io.quarkiverse.langchain4j:quarkus-langchain4j-vertex-ai-gemini` (pilotée via le BOM Quarkiverse LangChain4j).
   - **Authentification préalable au démarrage** : Authentification via Google Cloud Application Default Credentials (ADC) effectuée préalablement au démarrage des agents via `gcloud auth application-default login` (ou `gcloud auth application login`), éliminant l'usage de clés d'API statiques.
2. **Encapsulation Hexagonale Stricte** :
   - **Déclaration `@RegisterAiService`** : Les interfaces de services d'IA (ex. `GeminiDiagnosticAiService`, `GeminiRemediationAiService`) sont **exclusivement** déclarées dans `infrastructure.adapter.outbound.llm`.
   - **Adaptateur Sortant** : Une classe CDI (ex. `GeminiDiagnosticAdapter`, `GeminiRemediationAdapter`) injecte le service IA et implémente l'interface de port sortant du domaine (`domain.port.outbound.DiagnosticLlmPort`, `domain.port.outbound.RemediationLlmPort`).
   - **Séparation des Modèles** : L'adaptateur LLM assure la conversion entre les sorties LangChain4j / DTOs de réponse JSON structurés et les `record` immutables du domaine (`domain.model`).
   - **Interdiction dans le Domaine** : Aucune annotation LangChain4j (`@RegisterAiService`, `@SystemMessage`, `@UserMessage`, `@Description`) ne doit franchir la frontière de l'infrastructure.
3. **Configuration Standard (`application.properties`)** :
   ```properties
   # Configuration Google Gemini Vertex AI via Quarkus LangChain4j (authentifié par gcloud auth ADC)
   quarkus.langchain4j.vertexai.gemini.project-id=${GCP_PROJECT_ID:dummy-project}
   quarkus.langchain4j.vertexai.gemini.location=${GCP_LOCATION:us-central1}
   quarkus.langchain4j.vertexai.gemini.chat-model.model-id=gemini-2.5-flash
   quarkus.langchain4j.vertexai.gemini.chat-model.temperature=0.0
   quarkus.langchain4j.vertexai.gemini.chat-model.max-output-tokens=4096
   quarkus.langchain4j.log-requests=false
   quarkus.langchain4j.log-responses=false
   ```
4. **Déterminisme & Structured Outputs** :
   - Température fixée à `0.0` pour maximiser la reproductibilité et la précision du diagnostic (RCA) et de la génération de patchs.
   - Utilisation de DTOs / Records d'infrastructure dédiés pour les retours structurés avant mapping vers le domaine.
5. **Résilience & Gestion des Quotas** :
   - Encapsuler les appels de l'adaptateur sortant avec MicroProfile Fault Tolerance (`@Retry`, `@Timeout`, `@CircuitBreaker`) pour absorber d'éventuels rate limits (HTTP 429) ou latences de l'API Gemini.

---

## 7. 🧪 Stratégie de Test

Les tests automatisés sont le garant de l'autonomie des agents :
1. **Tests Unitaires du Domaine (`*Test.java`)** :
   - Instanciation directe en Java pur avec JUnit 5 et AssertJ.
   - **Interdiction** de démarrer le contexte Quarkus (pas de `@QuarkusTest`).
   - Vitesse d'exécution : inférieure à 10ms par test.
2. **Tests d'Architecture (`ArchitectureTest.java`)** :
   - Exécutés avec ArchUnit JUnit 5 à chaque build maven.
   - 0 violation tolérée.
3. **Tests d'Intégration d'Adaptateurs (`*IT.java` ou `@QuarkusTest`)** :
   - Tests d'API REST via `RestAssured`.
   - Utilisation des Dev Services Quarkus (Loki, WireMock, conteneurs de test).
   - Mocking des ports sortants via `@InjectMock` uniquement si l'externalité ne peut être levée par un Dev Service.

---

## 8. 🚦 Protocole A2A (Spécification des Échanges)

### Contrat de Tâche A2A
Toutes les interactions inter-agents respectent la structure de données suivante :

```json
{
  "taskId": "task-uuid-v4",
  "sourceAgent": "agent-sentinel",
  "targetAgent": "agent-diagnostic",
  "status": "SUBMITTED",
  "createdAt": "2026-11-26T10:00:00Z",
  "updatedAt": "2026-11-26T10:00:00Z",
  "payload": {
    "incidentId": "INC-8492",
    "service": "billing-service",
    "symptoms": ["HTTP 500 spike", "NullPointerException in PaymentProcessor.java:42"],
    "metricsSnapshot": {
      "errorRate": 0.42,
      "p99LatencyMs": 1850
    }
  },
  "diagnosis": null,
  "remediation": null,
  "humanApproval": null
}
```

### Transition vers `INPUT_REQUIRED` et Validation HITL
Lorsqu'un patch a été généré et que la suite de tests unitaires passe avec succès dans le conteneur sandbox, `agent-remediation` fait transiter la tâche vers `INPUT_REQUIRED` :

```json
{
  "taskId": "task-uuid-v4",
  "status": "INPUT_REQUIRED",
  "remediation": {
    "gitBranch": "fix/INC-8492-null-check-payment",
    "diff": "--- a/PaymentProcessor.java\n+++ b/PaymentProcessor.java\n@@ -42,1 +42,3 @@\n- return account.getBalance();\n+ if (account == null) throw new InvalidAccountException();\n+ return account.getBalance();",
    "testResults": {
      "testsRun": 14,
      "failures": 0,
      "errors": 0,
      "executionTimeMs": 320
    }
  },
  "humanApproval": {
    "required": true,
    "actionsAllowed": ["APPROVE", "REJECT"],
    "promptMessage": "Review the patch for INC-8492. Do you approve deployment?"
  }
}
```

---

## 9. 📋 Directives d'Exécution pour les Agents IA (Agent Harness Directives)

Quand un agent IA reçoit une consigne de développement sur ce projet, il doit exécuter le cycle de travail suivant :

### Protocole de Travail Étape par Étape
1. **Analyse Préalable** :
   - Consulter la structure existante et vérifier que le module ciblé respecte les packages hexagonaux.
2. **Démarche TDD (Test-Driven Development)** :
   - Écrire d'abord le test unitaire du modèle ou cas d'utilisation de domaine.
   - Implémenter le code métier pur dans `domain`.
   - Implémenter le cas d'utilisation dans `application`.
   - Créer ou enrichir l'adaptateur dans `infrastructure`.
3. **Contrôle d'Architecture & Compilation** :
   - Exécuter la suite de tests et particulièrement ArchUnit :
     ```bash
     ./mvnw clean test
     ```
   - Corriger immédiatement toute violation de package ou de dépendance interdite avant de poursuivre.
4. **Validation Clean Code** :
   - Vérifier l'absence de fuite technique dans le domaine (aucun import Jakarta/Quarkus/Jackson).
   - Vérifier l'immutabilité et l'exhaustivité des pattern matching.

### 🚫 Anti-Patterns Strictement Interdits
- ❌ **Domain Leakage** : Utiliser des annotations Jackson (`@JsonProperty`), JPA (`@Entity`) ou Jakarta (`@Inject`) dans la couche `domain`.
- ❌ **LLM / LangChain4j Leakage** : Utiliser des annotations ou types LangChain4j (`@RegisterAiService`, `@SystemMessage`, `@UserMessage`, `@Description`) ou du SDK Gemini dans les couches `domain` ou `application`. L'accès au LLM est un détail d'infrastructure encapsulé derrière un port sortant (`domain.port.outbound`).
- ❌ **Package Root Inconsistency** : Déclarer des classes hors du package racine `info.touret.observabilityagent.<agent>`.
- ❌ **Smart Controllers** : Mettre de la logique de calcul, de validation complexe ou de décision dans les contrôleurs REST. Tout passe par un Use Case.
- ❌ **Anemic Domain** : Créer des entités purement porteuses de getters/setters sans invariants ni comportement métier.
- ❌ **Bypass ArchUnit** : Désactiver (`@Disabled`), supprimer ou assouplir une règle ArchUnit sans instruction explicite de l'utilisateur.
- ❌ **Field Injection** : Utiliser `@Inject` sur des variables membres privées. Seule l'injection par constructeur est tolérée.
- ❌ **Ignorer l'état `INPUT_REQUIRED`** : Déployer ou fusionner un patch sans passer par l'étape formelle d'approbation humaine.

---

## 10. ✅ Définition du "Fini" (Definition of Done)

Toute tâche exécutée par un agent IA est considérée comme terminée uniquement si :
- [ ] Le code compile avec **Java 25** sans avertissement bloquant.
- [ ] Le package racine respecte rigoureusement `info.touret.observabilityagent.<agent>`.
- [ ] Les règles **ArchUnit** passent avec **0 violation**.
- [ ] Les tests unitaires de domaine s'exécutent en moins de **10ms**.
- [ ] Les intégrations LLM (LangChain4j & Google Gemini) sont isolées dans `infrastructure.adapter.outbound.llm` derrière des ports sortants.
- [ ] Les mappers **MapStruct** sont générés et testés.
- [ ] Les DTOs et états A2A sont documentés et typés par des `record` / `sealed types`.
- [ ] Aucune dépendance externe interdite n'est présente dans `domain`.
