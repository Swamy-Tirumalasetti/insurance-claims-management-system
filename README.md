# Insurance Claims Management System

A Java 17 and Spring Boot REST API for managing insurance customers, policies, and claims. This README has two purposes: a chronological build journal to help me remember what I did, and a concise interview summary of the work.

## Project status — November 28, 2026

**Phase 1: Core application — complete**  
**Phase 2: Amazon RDS integration — complete**  
**Phase 3: Amazon S3 claim documents — complete**

## Part 1: Personal build journal

Read this section from top to bottom to recall how the project was built. When continuing the project, add the actual actions and verification results under the relevant phase; keep planned work marked as planned until it succeeds.

### Phase 1 — Build the core application

#### Step 1 — Create the Spring Boot project

**What I did:** Generated `Java_Aws_Aflac_Application` with Java 17 and the Spring Web, Spring Data JPA, MySQL Connector/J, and Lombok dependencies. Opened it in IntelliJ and aligned the project SDK/compiler with JDK 17.

**Result:** A Maven-based Spring Boot project that builds against Java 17.

#### Step 2 — Set up Git and GitHub

**What I did:** Initialized and used the `main` branch, committed the project in milestones, and pushed it to the GitHub repository. Kept build output and IDE files out of version control with `.gitignore`.

**Result:** The project and its progress are tracked in GitHub as separate setup and API milestones.

#### Step 3 — Connect the application to local MySQL

**What I did:** Configured the application to use the local MySQL database `insurance_claims_db`, with Hibernate set to update the schema. Kept the database password outside the committed configuration in an environment variable.

**Result:** The application can use MySQL for local persistence, and Hibernate can create/update the mapped schema.

#### Step 4 — Model the insurance data

**What I did:** Created JPA entities and `JpaRepository` interfaces for `Customer`, `Policy`, `Claim`, and `ClaimDocument`. Connected policies to customers, claims to policies, and claim documents to claims with `@ManyToOne` relationships and foreign keys. Used `BigDecimal` for monetary amounts.

**Result:** A relational persistence model for the customer → policy → claim → document flow. At this stage, `ClaimDocument` represented metadata; Phase 3 later added the actual S3 file operations.

#### Step 5 — Define API request and response data

**What I did:** Created Java record DTOs for customer, policy, and claim requests and responses. Requests refer to existing records using IDs such as `customerId` and `policyId`.

**Result:** The API has explicit data contracts and returns DTOs rather than serializing JPA entities directly.

#### Step 6 — Implement business services

**What I did:** Added customer, policy, and claim services to map DTOs to entities, call repositories, and map saved entities back to response DTOs. Policy creation checks that the customer exists. Claim submission checks that the policy exists, rejects a claimed amount above policy coverage, and sets the initial status to `SUBMITTED`. Policy and claim write/retrieval methods use transactions.

**Result:** Core business rules are handled in the service layer, separate from HTTP request handling.

#### Step 7 — Expose REST endpoints and errors

**What I did:** Added REST controllers for customers, policies, and claims. Create endpoints return `201 Created`; retrieval endpoints return `200 OK`. Added centralized exception handling for bad requests (`400`) and missing records (`404`).

**Result:** The core workflows are available over HTTP:

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/customers` | Create a customer |
| `GET` | `/customers/{id}` | Retrieve a customer |
| `POST` | `/policies` | Create a policy |
| `GET` | `/policies/{id}` | Retrieve a policy |
| `POST` | `/claims` | Submit a claim |
| `GET` | `/claims/{id}` | Retrieve a claim |
| `GET` | `/claims` | List claims |

#### Step 8 — Verify the end-to-end flow

**What I did:** Used Postman to send API requests and MySQL Workbench to inspect persisted data and relationships.

**Result:** Verified the request-to-service-to-repository-to-MySQL flow for the core create/retrieve scenarios.

### Phase 2 — Connect persistence to Amazon RDS (complete)

#### Step 1 — Provision the managed MySQL database

**What I did:** Provisioned the AWS RDS MySQL 8.0 instance `insurance-claims-rds` with the initial database `insurance_claims_db`.

**Result:** The application has a managed MySQL database in AWS instead of relying only on local MySQL.

#### Step 2 — Configure network access for local development

**What I did:** Enabled public access temporarily for local testing and configured the RDS VPC security group to allow inbound TCP port `3306` from my IP address.

**Result:** My local application and MySQL Workbench could reach the RDS database. This is a development setup; for production, disable public access and allow database traffic only from the application tier's security group.

#### Step 3 — Add a Spring `rds` profile

**What I did:** Added `application-rds.properties` with the RDS endpoint, username, and password supplied through `RDS_ENDPOINT`, `RDS_USERNAME`, and `RDS_PASSWORD` environment variables in the IntelliJ run configuration. Started the application using the `rds` profile.

**Result:** The same Java application can target local MySQL or AWS RDS through configuration, without changing its business logic. Credentials remain outside the committed configuration.

#### Step 4 — Verify the cloud database and application flow

**What I did:** Connected MySQL Workbench to the RDS endpoint on port `3306`. Sent `POST` and `GET` requests for customers, policies, and claims through Postman while the application was running with the `rds` profile. Checked the resulting records and foreign-key relationships in the RDS database.

**Result:** Verified the application-to-RDS JDBC connection, Hibernate schema creation, API persistence, and successful reads/writes against the cloud database.

#### Phase 2 request flow

`Postman (POST/GET)` → `Spring Boot (rds profile)` → `AWS RDS MySQL (port 3306)` → `verified in MySQL Workbench`

**Security note:** The RDS security group currently allows access from my IP for local testing. Keep this restricted, and remove public access/use application-tier-only database access for a production deployment.

#### Phase 2 — What each step demonstrates

| Layer / tool | Hands-on work | Interview purpose |
|---|---|---|
| AWS RDS | Provisioned a managed MySQL 8.0 instance and initialized `insurance_claims_db`. | Uses a managed database service rather than operating the database server directly. |
| VPC security group | Allowed inbound TCP `3306` from my IP for temporary local development access. | Demonstrates network-level access control; production access should come only from the application tier. |
| MySQL Workbench | Connected to the RDS endpoint and inspected generated tables and persisted records. | Independently verifies the cloud database schema and data. |
| Spring Boot `rds` profile | Added RDS-specific configuration and selected it when running the application; supplied connection settings through IntelliJ environment variables. | Separates environment configuration from Java business logic and keeps credentials out of Git. |
| Postman | Sent customer, policy, and claim POST/GET requests to the running application. | Confirms API operations persist and retrieve related data through the cloud database. |

### Phase 3 — Store claim documents in Amazon S3 (complete)

#### Step 1 — Create the S3 bucket and add the SDK

**What I did:** Created an S3 bucket for insurance claim documents and added the AWS SDK for Java 2.x S3 dependency to the Maven project.

**Result:** The project can use AWS SDK S3 APIs to communicate with the bucket.

#### Step 2 — Configure the S3 client and credentials

**What I did:** Added an `S3Client` Spring bean configured for the `ap-south-1` region and `DefaultCredentialsProvider`. I did not put access keys in the Java client configuration; the provider discovers credentials from the environment/profile chain.

**How the local credentials were found:** Earlier, I configured AWS CLI credentials on this Windows machine. The CLI output you shared shows that the active profile was `default` and its access key source was the shared credentials file, located at `%USERPROFILE%\.aws\credentials`; the region comes from the shared AWS config. The Java SDK's default credentials provider also checks the standard credential sources, including environment variables and the shared profile credentials file. Since the app ran locally without a different source taking precedence, it found the existing `default` profile credentials. The SDK did not create credentials or discover them from the bucket.

The CLI identity output identified an IAM **user**, so the shown run used that user's keys directly. Although an `s3-role` profile is also present in the AWS config, the output says no profile was selected; that means the role profile was not the identity used in that CLI check. To use the role profile, explicitly select/configure it (for example with `AWS_PROFILE=s3-role`) and verify the resulting caller identity. Authentication identifies who the caller is; IAM policies determine which S3 actions that identity can perform.

**Interview purpose:** The AWS SDK default provider chain avoids embedding long-lived keys in source code and supports changing credential sources between local development and AWS-hosted environments.

#### Step 3 — Upload documents and save metadata in RDS

**What I did:** Added claim-document endpoints and service logic. The upload endpoint checks the claim exists and the file is non-empty, creates a unique S3 object key under `claims/{claimId}/`, uploads the file to S3, then saves its filename, bucket, key, status, and claim relationship in the RDS `claim_documents` table.

**Result:** The file content is stored in S3; RDS stores the metadata and the association to its claim. The database no longer stores the document bytes.

#### Step 4 — List, download, and delete documents

**What I did:** Added endpoints to list documents for a claim, download a document by its metadata record, and delete a document. The service checks that the requested document belongs to the claim; deletion removes the S3 object and then its RDS metadata row.

**Result:** Claim documents can be managed through the application while keeping file storage in S3 and relational metadata in RDS.

#### Phase 3 request flow

`Postman multipart upload` → `Spring Boot claim-document API` → `S3 stores file bytes` + `RDS stores document metadata` → `list/download/delete through API`

#### Phase 3 API endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/claims/{claimId}/documents` | Upload a multipart file (`file`) for a claim |
| `GET` | `/claims/{claimId}/documents` | List a claim's document metadata |
| `GET` | `/claims/{claimId}/documents/{docId}/download` | Download a claim document |
| `DELETE` | `/claims/{claimId}/documents/{docId}` | Delete the S3 object and its metadata |

**Credential safety:** Never commit AWS access keys or database passwords. The IAM access-key values were pasted into the conversation, so treat them as exposed: deactivate/delete that access key, create a replacement, update the local credentials file, and check that no credentials are staged or committed. For AWS deployment, prefer an EC2 instance role or another short-lived role-based identity rather than long-lived IAM user keys.

### Further AWS deployment and operations (planned)

EC2, an Application Load Balancer (ALB), Lambda, and CloudWatch are part of the broader project goal. Their integration/deployment is not recorded as completed yet. Add a dated build-journal step and the actual verification result for each service when work begins and succeeds.

## Part 2: Interview-ready summary

### 30-second pitch

> I built the backend for an Insurance Claims Management System using Java 17, Spring Boot, Spring Data JPA, and MySQL. I modeled customers, policies, claims, and claim-document metadata as relational entities, then added record-based DTOs, repository-backed services, REST endpoints, and centralized exception handling. The claim workflow validates its policy and prevents claims from exceeding coverage. I connected the application to AWS RDS using a Spring profile, then integrated S3 for claim documents: file bytes go to S3 while document metadata stays in RDS. The S3 client uses the AWS SDK default credentials provider, so local credentials come from the standard AWS credential profile rather than hardcoded Java keys. I verified the core API and RDS workflows with Postman and MySQL Workbench.

### Phase 2 — 30-second RDS pitch

> After building and testing the application locally, I connected its persistence layer to an AWS RDS MySQL 8.0 instance without changing the Java business logic. I added a dedicated Spring `rds` profile and supplied the RDS endpoint and credentials through environment variables. For local testing, I temporarily enabled public access and restricted the VPC security group on port 3306 to my IP. I verified the connection and schema through MySQL Workbench, then tested customer, policy, and claim POST/GET requests with Postman and confirmed the persisted records in RDS.

### Phase 3 — 30-second S3 pitch

> I created an S3 bucket for claim documents and added the AWS SDK for Java 2.x. I configured an S3 client bean with the AWS region and `DefaultCredentialsProvider`, rather than hardcoding keys in Java. On my Windows development machine, the provider found the default AWS profile credentials that I had previously configured for the AWS CLI in the shared credentials file. I added upload, list, download, and delete APIs: S3 stores the file bytes, while RDS stores each document's S3 bucket/key and its claim relationship.

### Interview flow

**Phase 1 — setup → persistence → API → verification:** Spring Boot project with Java 17 and Maven → local MySQL, JPA entities, relationships, and repositories → record DTOs, transactional services, REST controllers, and exception handling → Postman requests and MySQL Workbench checks.

**Phase 2 — provision → secure → configure → verify:** RDS MySQL instance → security-group ingress restricted to my IP for local testing → Spring `rds` profile with environment-based configuration → Postman API requests → verify schema and records in MySQL Workbench.

**Phase 3 — bucket → credentials → object + metadata → document APIs:** Create S3 bucket → add SDK and region-configured S3 client with default credentials provider → upload file bytes to S3 and save object metadata/claim association in RDS → list, download, and delete through REST endpoints.

**Why this design:** DTOs keep API contracts separate from database entities; repositories reduce persistence boilerplate; service-layer checks enforce domain rules; transactions protect database operations; and end-to-end testing confirms the request reaches and persists in MySQL.
