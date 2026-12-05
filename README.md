# Insurance Claims Management System

A Java 17 and Spring Boot REST API for managing insurance customers, policies, and claims. This README has two purposes: a chronological build journal to help me remember what I did, and a concise interview summary of the work.

## Project status — December 5, 2026

- **Phase 1: Core application — complete**
- **Phase 2: Amazon RDS integration — complete**
- **Phase 3: Amazon S3 claim documents — complete**
- **Phase 4: EC2 deployment — complete**
- **Phase 5: Application Load Balancer — complete**
- **Phase 6: Auto Scaling Group design — documented; AWS resources not deployed**
- **Phase 7: S3-to-Lambda event integration — complete**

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

### Phase 4 — Deploy the application to Amazon EC2 (complete)

#### Target architecture

```text
Postman on Windows --HTTP :8080--> EC2 (Amazon Linux 2023, Spring Boot, IAM instance role)
                                         |-- MySQL :3306 --> RDS
                                         `-- HTTPS --------> S3
```

The application runs on EC2. Its attached IAM role supplies temporary AWS credentials to the AWS SDK for S3; JDBC connects to RDS separately. RDS access is controlled by VPC networking and database credentials, not by attaching `AmazonRDSFullAccess` to the EC2 role.

#### Step 1 — Configure the EC2 role and security groups

**What I did:** Created an IAM role trusted by the EC2 service and attached it to the instance. The AWS SDK v2 `DefaultCredentialsProvider` obtains temporary instance-role credentials from EC2 instance metadata (IMDS); no static AWS access keys are needed on the instance.

**Least-privilege guidance:** Grant only the S3 actions the application needs, scoped to this bucket's objects (for example `s3:PutObject`, `s3:GetObject`, and `s3:DeleteObject` on `arn:aws:s3:::<bucket-name>/*`). Normal JDBC access to RDS does not require `AmazonRDSFullAccess`; use database credentials unless RDS IAM database authentication is explicitly configured.

**Security groups:**

| Security group | Inbound rule | Source |
|---|---|---|
| EC2 | SSH TCP `22` | My IP only |
| EC2 | Application TCP `8080` | My IP for testing; use an ALB or a deliberately public rule for broader access |
| RDS | MySQL TCP `3306` | EC2 security group ID (`sg-...`) |

Keep RDS private when possible. The RDS rule should reference the EC2 security group, not a changing home IP. Keep S3 Block Public Access enabled; S3 does not use security groups.

#### Step 2 — Build and copy the executable JAR from Windows

Build from the repository root, then copy the JAR and connect from PowerShell. Update the key and EC2 address placeholders for the deployment:

```powershell
.\mvnw.cmd clean package

# Restrict access to the private key on Windows.
icacls ".\insurance-claims-aflac.pem" /inheritance:r
icacls ".\insurance-claims-aflac.pem" /grant:r "$($env:USERNAME):(R)"

scp -i ".\insurance-claims-aflac.pem" `
  ".\target\Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar" `
  ec2-user@<EC2-PUBLIC-IP>:~/

ssh -i ".\insurance-claims-aflac.pem" ec2-user@<EC2-PUBLIC-IP>
```

#### Step 3 — Run the JAR on Amazon Linux 2023

Install Java 17 if needed and check the runtime:

```bash
sudo dnf install -y java-17-amazon-corretto
java -version
ls -lh ~/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar
```

Select the `rds` Spring profile and supply the JDBC settings at runtime. Before packaging, remove literal database credentials from `application-rds.properties`—that file is bundled into the JAR. Use environment-variable placeholders or a secret manager; runtime overrides do not remove secrets already packaged:

```bash
export SPRING_PROFILES_ACTIVE=rds
export SPRING_DATASOURCE_URL='jdbc:mysql://<RDS-ENDPOINT>:3306/insurance_claims_db'
export SPRING_DATASOURCE_USERNAME='<RDS-USERNAME>'
read -rsp 'RDS password: ' SPRING_DATASOURCE_PASSWORD; echo
export SPRING_DATASOURCE_PASSWORD
```

Run in the foreground while debugging:

```bash
java -jar ~/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar
```

For a basic detached learning run, log output to a file:

```bash
nohup java -jar ~/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar > ~/app.log 2>&1 &
tail -f ~/app.log
```

For a durable production service, use a managed process such as `systemd` and centralize logs/monitoring rather than relying on `nohup`.

#### Step 4 — Verify through Postman

With the EC2 security group allowing the client, call the public IPv4 address or the exact public DNS name shown in the EC2 console:

```text
http://<EC2-PUBLIC-IP>:8080/customers
http://<EC2-PUBLIC-DNS>:8080/customers
```

Use the project's documented API routes for other requests, including the claim-document endpoints. Use `http://` only when TLS has not been configured; use HTTPS through an ALB or another TLS endpoint when available.

**Result:** Verified the Postman → EC2 Spring Boot API → RDS and S3 flow. RDS accepts database traffic from the EC2 security group; the application role authorizes S3 object operations.

#### Phase 4 — Interview revision

| Topic | Concise answer |
|---|---|
| S3 authentication on EC2 | I attached an IAM instance role. AWS SDK v2's `DefaultCredentialsProvider` retrieves rotating temporary credentials from EC2 instance metadata, so I don't keep long-lived AWS keys on the instance. |
| RDS network security | I kept RDS private and allowed MySQL port `3306` from the EC2 security group only. This avoids allowing database traffic from arbitrary public IPs. |
| EC2 public endpoint | I used the EC2 public IPv4 address or the exact public DNS name from the console for Postman. The address can change after Stop/Start; an Elastic IP or load balancer provides a more stable endpoint. |
| Keeping the app running | I used `nohup` with redirected output for a basic test deployment; for production I would use `systemd` or a managed deployment platform and centralized logging. |

**Operational reminders:** EC2 public IPv4/DNS can change after Stop/Start unless an Elastic IP is assigned. The ALB provides the public endpoint; keep EC2 port `8080` restricted to the ALB security group and RDS port `3306` restricted to the EC2 security group. Use Secrets Manager or another protected runtime configuration for database credentials.

### Phase 5 — Add an Application Load Balancer (complete)

#### What I configured and why

1. **Security-group chaining:** `aflac-alb-sg` allows inbound HTTP on port `80` from the internet. `aflac-ec2-sg` allows application traffic on `8080` only from `aflac-alb-sg`; `aflac-rds-sg` allows MySQL on `3306` only from `aflac-ec2-sg`. This prevents clients from bypassing the load balancer to reach the application port directly and avoids depending on my changing home IPv4 address. Security groups are stateful, so response traffic for permitted connections is automatically allowed.
2. **Target group:** Created `aflac-app-tg` for the EC2 application on port `8080`, with an HTTP health check to `/customers/1` (a route that returns `200 OK`). The target group registers the backend and reports whether it is healthy enough to receive traffic.
3. **Load balancer and listener:** Created the internet-facing Application Load Balancer `aflac-claims-alb`, enabled in at least two Availability Zones, attached `aflac-alb-sg`, and configured an HTTP port `80` listener to forward requests to `aflac-app-tg`.
4. **Postman verification:** Called `http://aflac-claims-alb-1303546647.ap-south-1.elb.amazonaws.com/customers/1`. HTTP uses port `80` by default, so no port is needed in the URL.

#### Request flow

```text
Postman --HTTP :80--> ALB listener --forward--> aflac-app-tg
                                              --private VPC connection :8080-->
EC2 / Spring Boot --> CustomerController --> service/JPA --> RDS MySQL :3306
Postman <-- JSON response <-- ALB <-- EC2

Claim-document operations also use the EC2 instance role to access S3 over HTTPS.
```

The ALB DNS name is the client-facing entry point; it resolves to ALB addresses, which AWS can change. The ALB accepts the client connection on port `80` and opens a separate backend connection to the EC2 private IP on port `8080`. Spring Boot/Tomcat routes the request to the controller, and the application accesses RDS through the EC2-to-RDS security-group rule. The response follows the established connections back through the ALB.

#### Issues I resolved

| Symptom | Cause | Resolution |
|---|---|---|
| Target showed `Unused` | The EC2 instance was in `ap-south-1b`, which was not enabled in the ALB network mapping. | Enabled the required Availability Zone on the ALB (with the second AZ required for an ALB). |
| Target showed `Unhealthy` | The application was stopped after an EC2 stop/start, and the configured health-check URL was misspelled or unavailable. | Restarted the JAR and used the working `GET /customers/1` route for the health check. |
| Rules depended on my public IPv4 | Backend security-group rules referenced my changing client IP instead of the upstream tier. | Referenced the ALB security group on EC2 port `8080` and the EC2 security group on RDS port `3306`. |

**Result:** The target became healthy and I verified the API through the ALB DNS endpoint in Postman. This gives clients one stable DNS entry point and keeps backend ports restricted; it does not give the current single-EC2 setup instance-level redundancy.

#### Horizontal scaling and failover — interview concepts

These are the next-step design, not resources I created in this phase. For horizontal scaling, I could make a golden AMI with the runtime and application setup, then use a Launch Template and Auto Scaling Group to launch instances across Availability Zones and register them with the target group. Since application data is in RDS and claim files are in S3, EC2 instances can remain stateless; credentials should still be supplied securely at runtime. For failover, the ALB periodically health-checks each target and stops routing new requests to targets that fail the configured unhealthy threshold. It resumes routing after a target passes its healthy threshold. This protects traffic only when another healthy target exists; an Auto Scaling Group would be needed to replace failed instances automatically.

## Part 2: Interview-ready summary

### 30-second pitch

> I built the backend for an Insurance Claims Management System using Java 17, Spring Boot, Spring Data JPA, and MySQL. I modeled customers, policies, claims, and claim-document metadata as relational entities, then added record-based DTOs, repository-backed services, REST endpoints, and centralized exception handling. The claim workflow validates its policy and prevents claims from exceeding coverage. I connected the application to AWS RDS using a Spring profile, then integrated S3 for claim documents: file bytes go to S3 while document metadata stays in RDS. The S3 client uses the AWS SDK default credentials provider, so local credentials come from the standard AWS credential profile rather than hardcoded Java keys. I verified the core API and RDS workflows with Postman and MySQL Workbench.

### Phase 2 — 30-second RDS pitch

> After building and testing the application locally, I connected its persistence layer to an AWS RDS MySQL 8.0 instance without changing the Java business logic. I added a dedicated Spring `rds` profile and supplied the RDS endpoint and credentials through environment variables. For local testing, I temporarily enabled public access and restricted the VPC security group on port 3306 to my IP. I verified the connection and schema through MySQL Workbench, then tested customer, policy, and claim POST/GET requests with Postman and confirmed the persisted records in RDS.

### Phase 3 — 30-second S3 pitch

> I created an S3 bucket for claim documents and added the AWS SDK for Java 2.x. I configured an S3 client bean with the AWS region and `DefaultCredentialsProvider`, rather than hardcoding keys in Java. On my Windows development machine, the provider found the default AWS profile credentials that I had previously configured for the AWS CLI in the shared credentials file. I added upload, list, download, and delete APIs: S3 stores the file bytes, while RDS stores each document's S3 bucket/key and its claim relationship.

### Phase 4 — 30-second EC2 deployment pitch

> I deployed the Spring Boot JAR to Amazon Linux 2023 on EC2 and attached an IAM instance role so the AWS SDK could access S3 using temporary credentials. I restricted RDS MySQL ingress to the EC2 security group and ran the application with the RDS profile. I verified the deployed API with Postman, including its RDS-backed workflows and S3 document operations.

### Phase 5 — 30-second ALB pitch

> I placed an internet-facing Application Load Balancer across two Availability Zones in front of my EC2 application. Its port 80 listener forwards to a target group on port 8080, and the health check uses a working Spring Boot endpoint. I chained security groups so only the ALB can reach the application port and only EC2 can reach RDS. When the target was initially unused, I enabled its Availability Zone on the ALB; when it was unhealthy, I restarted the application and corrected the health-check path. I then verified the API through the ALB DNS endpoint. For production scaling, I would add an Auto Scaling Group and multiple healthy targets.

### Phase 6 — Auto Scaling Group and scaling (interview design)

**Status:** The ALB and target group described above were configured and tested. The Launch Template and Auto Scaling Group below are a proposed next step, not resources deployed in this project. Treat the capacity limits and scaling targets as interview examples to tune with load testing, not as measured production settings.

#### Architecture and request flow

```text
Clients -> ALB listener -> aflac-app-tg -> healthy EC2 instances in the ASG
                                            |-> RDS MySQL
                                            |-> S3 claim documents
```

In a production extension, a **Launch Template** would define the AMI, instance type, security groups, and instance profile. The AMI could include Java 17 and the application startup setup; secrets should be injected securely at runtime, not baked into the image. An **Auto Scaling Group (ASG)** would maintain EC2 capacity across at least two Availability Zones and use the launch template to replace or add instances. Linking the ASG to `aflac-app-tg` automatically registers new instances and deregisters terminating ones. The ALB sends requests only to healthy targets. The project's tested health-check path is `GET /customers/1`; a dedicated readiness endpoint would be preferable for production.

#### Two target-tracking examples

Target tracking is a feedback policy: choose a metric and target value, and AWS adjusts capacity to keep the metric near that target. The following example uses **Min = 1, Desired = 2, Max = 3**:

| Signal | Example policy | Why it helps |
|---|---|---|
| Average ASG CPU utilization | Target 70% | Adds compute capacity when application work is CPU-bound. Target tracking adjusts capacity based on the metric; “70%” is a target, not a guarantee of an exact three-datapoint trigger or an instant scale-out. |
| `ALBRequestCountPerTarget` | Target 1,000 requests per target per minute | Can scale on request load before CPU becomes high, which may help when requests spend time waiting on I/O. The threshold is illustrative: establish a safe value with load testing and application latency/throughput measurements. |

For either policy, when the signal indicates more capacity is needed, the ASG launches an instance, waits for it to become healthy in the target group, and the ALB can then distribute requests across the available targets. When demand falls, scale-in removes excess capacity while respecting the minimum. With multiple target-tracking policies, any policy can cause scale-out; scale-in occurs only when all policies that enable scale-in agree it is appropriate.

#### Production details interviewers may probe

- **In-flight requests:** ALB target deregistration delay gives existing requests time to complete while stopping new requests to that target. Set it to suit request duration and configure graceful application shutdown too; an arbitrary short delay cannot protect a longer upload or transaction.
- **Startup and metric lag:** JVM and Spring Boot startup take time. Configure instance warm-up and health checks so a new instance is not treated as immediately ready for useful load; monitor scaling behavior under realistic traffic rather than relying on a generic cooldown number.
- **State and dependencies:** Keep instance-local disk and in-memory sessions out of the design. This project stores relational data in RDS and claim files in S3; stateless authentication is a design requirement if JWTs are used. More EC2 instances do not fix an RDS bottleneck and can increase connection pressure, so monitor database capacity and manage connection pools.
- **Availability versus cost:** `Min = 1, Desired = 2, Max = 3` permits scaling down to one instance, so it does not guarantee multi-instance availability at all times. A minimum of two across separate AZs improves resilience but costs more. Desired capacity is the current target and may change as scaling policies act; it is not a permanent baseline.

#### 30-second ASG pitch

> The project currently uses an ALB and a single EC2 target; I would extend it with a Launch Template and a multi-AZ Auto Scaling Group attached to the existing target group. I would use target tracking for average CPU and ALB requests per target, with thresholds chosen from load testing, so compute-heavy work and high request volume can both trigger scale-out. The ALB would route only to healthy instances and drain a target during scale-in. I would keep application state in RDS and S3, and monitor RDS connection pressure because adding EC2 instances does not remove a database bottleneck.

### Phase 7 — S3-to-Lambda event integration (complete)

#### Architecture and request flow

```text
Local Spring Boot (IntelliJ)
  -> AWS S3 bucket (ap-south-1)
  -> s3:ObjectCreated:* notification
  -> Lambda DocumentEventHandler
  -> CloudWatch Logs
```

The Spring Boot claim-document API uploads multipart files to S3. When S3 creates an object, its event notification invokes the Java Lambda function. The handler decodes the S3 object key, reads the bucket name and object size, validates the file extension and size, and writes the processing result to CloudWatch Logs.

The AWS resources and code used in this phase:

| Area | Implementation |
|---|---|
| Lambda handler | `com.aflac.Java_Aws_Aflac_Application.handler.DocumentEventHandler::handleRequest` |
| Lambda input/output | `RequestHandler<S3Event, String>` |
| Handler validations | PDF, PNG, JPG, and JPEG extensions; maximum size of 10 MB |
| Region | `ap-south-1` |
| Lambda execution role | `AWSLambdaBasicExecutionRole` for CloudWatch Logs plus `AmazonS3ReadOnlyAccess` for learning verification |
| S3 trigger | `s3:ObjectCreated:*` |

#### Maven Lambda packaging

Added `aws-lambda-java-core` and `aws-lambda-java-events` to `pom.xml`. Spring Boot repackaging was skipped so the package does not wrap application classes under `BOOT-INF/classes/`, and the Maven Shade plugin creates a flat shaded JAR with Lambda dependencies at the JAR root.

Build and inspect the artifact:

```bash
mvn clean package

jar tf target/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar \
  | grep DocumentEventHandler
```

The handler check should show a class path with no `BOOT-INF/` prefix:

```text
com/aflac/Java_Aws_Aflac_Application/handler/DocumentEventHandler.class
```

Maven may also create `original-*.jar` during packaging. Lambda should use the shaded JAR with the project artifact name, not the `original-*` file.

#### Deploy the shaded JAR

Upload the JAR to a deployment bucket in the same AWS region:

```bash
aws s3 cp target/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar \
  s3://<deployment-bucket>/lambda/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar \
  --region ap-south-1
```

Create or update the Lambda function using the deployment-bucket S3 URI:

```text
Runtime: Java 17
Handler:
com.aflac.Java_Aws_Aflac_Application.handler.DocumentEventHandler::handleRequest
Architecture: x86_64 (unless a verified compatible build is used)
S3 URI:
s3://<deployment-bucket>/lambda/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar
```

After uploading a changed JAR to the same S3 key, refresh Lambda code explicitly. AWS does not automatically redeploy Lambda because an S3 deployment object is overwritten:

```bash
aws lambda update-function-code \
  --function-name <lambda-function-name> \
  --s3-bucket <deployment-bucket> \
  --s3-key lambda/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar \
  --region ap-south-1
```

The equivalent refresh can be performed from the Lambda console under **Code → Upload from → Amazon S3 location**.

#### IAM and S3 trigger setup

1. Create or select an execution role for the Lambda function.
2. Attach `AWSLambdaBasicExecutionRole` so Lambda can write function logs to CloudWatch Logs.
3. Attach `AmazonS3ReadOnlyAccess` for this learning integration. Production should be replaced with a least-privilege policy that grants only the required read actions for the specific bucket/prefix.
4. Add an S3 event notification on the claim-document bucket with event type `s3:ObjectCreated:*`.
5. Allow S3 to invoke Lambda through the function's resource-based permission. AWS normally adds this permission when the trigger is configured correctly in the console.

The execution role belongs to Lambda and is used to authorize its AWS API calls. The S3 resource-based permission authorizes S3 to invoke the function. They are separate IAM authorization paths.

**How I explain it in an interview:** I first selected my S3 bucket and the `ObjectCreated` event in the Lambda console to add the trigger. AWS then added an event notification rule to that S3 bucket and automatically added an invocation permission to the Lambda function's resource-based policy. When an object is created, S3 checks that permission and sends the event notification to Lambda, which then invokes my `DocumentEventHandler`. This is a push-based integration: S3 pushes the event to Lambda, and I do not start a separate poller or scheduler. The resource-based policy authorizes S3 to call `lambda:InvokeFunction`; it is separate from the Lambda execution role. The execution role authorizes the handler itself after it starts, for example to create CloudWatch log streams and write handler output with `AWSLambdaBasicExecutionRole`. I would add S3 read permissions such as `AmazonS3ReadOnlyAccess` only if the handler needs to retrieve object metadata or file contents.

#### Verification performed

1. Uploaded a claim document through Postman to `POST /claims/{claimId}/documents` while Spring Boot ran locally.
2. Confirmed that Spring Boot uploaded the object under `claims/{claimId}/` in the S3 bucket.
3. Confirmed that S3 invoked the Lambda function and that invocation metrics appeared in the Lambda **Monitor** tab.
4. Opened the latest CloudWatch log stream and confirmed that the handler logged the event ID, bucket, decoded key, object size, and validation result.

Expected handler outcomes:

| Outcome | Meaning |
|---|---|
| `PROCESSED_SUCCESS` | The object metadata passed extension and 10 MB size validation |
| `REJECTED_INVALID_TYPE` | The object key did not use PDF, PNG, JPG, or JPEG |
| `REJECTED_FILE_TOO_LARGE` | The object size exceeded 10 MB |

#### Issues resolved

| Symptom | Root cause | Resolution |
|---|---|---|
| `ClassNotFoundException` for `DocumentEventHandler` | Spring Boot packaging placed classes below `BOOT-INF/classes/`, which was not the Lambda classloader layout expected for the configured handler | Disabled Spring Boot repackaging and used Maven Shade to produce a flat JAR |
| `NoSuchFileException` while checking the JAR | The command used a placeholder filename or inspected `original-*.jar` instead of the shaded artifact | Checked `target/Java_Aws_Aflac_Application-0.0.1-SNAPSHOT.jar` directly |
| Lambda continued running stale code | Replacing the S3 deployment object does not update Lambda's deployed code package | Re-imported the S3 URI in the Lambda console or ran `aws lambda update-function-code` |

#### Lambda interview concepts

- **Execution role vs. resource policy:** The execution role gives Lambda permission to make AWS API calls. The S3 trigger is a separate resource-based permission that gives `s3.amazonaws.com` permission to invoke Lambda.
- **Retries and failures:** An asynchronous S3 event source should use retry and destination or dead-letter configuration for durable failure handling in production. `ObjectCreated` events from S3 are typically sent asynchronously to Lambda from the S3 notification source.
- **Duplicate events:** S3/Lambda delivery can duplicate work. Use a stable object key or event ID to make downstream processing idempotent and avoid processing the same document repeatedly.
- **Lambda timeout and memory:** Configure enough memory/timeout for Java startup and processing. Monitor cold starts, duration, errors, throttles, and initialization.
- **Least privilege:** Keep handlers narrow: grant only required S3 read/write actions for the exact bucket and prefix, and use AWS managed roles only as a starting point.
- **JAR size:** The combined Spring and AWS dependencies can create a large JAR. Separate Lambda-specific dependencies and classes or use Lambda Layers/native packaging techniques only after measuring cold-start and deployment impact.

#### 30-second Phase 7 pitch

> I completed an S3-to-Lambda event pipeline for claim documents. Spring Boot uploads files to an S3 bucket, and an `ObjectCreated` event invokes a Java 17 Lambda handler. I packaged AWS Lambda core/events dependencies with Maven Shade into a flat JAR, because Spring Boot repackaging previously hid the handler under `BOOT-INF/classes`. I attached a Lambda execution role for CloudWatch Logs and S3 read access, configured the S3 resource-based invocation permission and trigger, and deployed from an S3 URI. After uploading through Postman, I verified invocation metrics and handler logs in CloudWatch. I also confirmed the stale-code issue and refreshed Lambda directly from the same deployment S3 key.

### Interview flow

**Phase 1 — setup → persistence → API → verification:** Spring Boot project with Java 17 and Maven → local MySQL, JPA entities, relationships, and repositories → record DTOs, transactional services, REST controllers, and exception handling → Postman requests and MySQL Workbench checks.

**Phase 2 — provision → secure → configure → verify:** RDS MySQL instance → security-group ingress restricted to my IP for local testing → Spring `rds` profile with environment-based configuration → Postman API requests → verify schema and records in MySQL Workbench.

**Phase 3 — bucket → credentials → object + metadata → document APIs:** Create S3 bucket → add SDK and region-configured S3 client with default credentials provider → upload file bytes to S3 and save object metadata/claim association in RDS → list, download, and delete through REST endpoints.

**Phase 4 — role → network → deploy → verify:** Attach least-privilege EC2 instance role for S3 → allow EC2-to-RDS traffic by security group → copy and run the JAR on Amazon Linux → exercise the public API with Postman.

**Phase 5 — ALB → target group → health check → verify:** Expose HTTP through an internet-facing ALB → forward to EC2 port `8080` → restrict backend ingress to the ALB security group → verify through the ALB DNS endpoint.

**Phase 6 — Launch Template → ASG → target tracking → replacement:** Document a golden-AMI/Launch-Template design → maintain capacity across Availability Zones in an ASG → attach the ASG to the ALB target group → use measured CPU/request targets and let the ALB route only to healthy instances.

**Phase 7 — S3 upload → event notification → Lambda → logs:** Spring Boot stores claim-document bytes in S3 → `ObjectCreated` invokes Lambda → the Java handler validates key metadata and size → CloudWatch records the event and validation outcome → refresh the Lambda code package after replacing the deployment JAR in S3.

**Why this design:** DTOs keep API contracts separate from database entities; repositories reduce persistence boilerplate; service-layer checks enforce domain rules; transactions protect database operations; and end-to-end testing confirms the request reaches and persists in MySQL.
