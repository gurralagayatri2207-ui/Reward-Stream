.PHONY: verify test-unit test-domain test-pipeline infra-up infra-down
# On Windows without make, run the commands directly (see README "Quick start").
verify:        ## full backend build: unit tests + Testcontainers integration tests (needs Docker)
	./mvnw clean verify
test-unit:     ## backend unit tests only (no Docker needed)
	./mvnw test
test-domain:   ## dependency-free check of the Java reward math (plain javac, no Maven)
	mkdir -p target/rs-smoke && javac -d target/rs-smoke rewards-service/src/main/java/com/rewardstream/rewards/rules/*.java rewards-service/src/test/java/com/rewardstream/rewards/rules/SmokeCheck.java && java -cp target/rs-smoke com.rewardstream.rewards.rules.SmokeCheck
test-pipeline: ## Python data pipeline tests
	cd data-pipeline && python -m pytest -q
infra-up:
	docker compose up -d
infra-down:
	docker compose down
