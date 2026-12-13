.PHONY: test-domain test-pipeline test-db infra-up infra-down
test-domain:   ## dependency-free check of the Java reward math (no Maven needed)
	mkdir -p /tmp/rs-out && javac -d /tmp/rs-out rewards-service/src/main/java/com/rewardstream/rewards/rules/*.java rewards-service/src/test/java/com/rewardstream/rewards/rules/SmokeCheck.java && java -cp /tmp/rs-out com.rewardstream.rewards.rules.SmokeCheck
test-pipeline: ## Python data pipeline tests
	cd data-pipeline && python -m pytest -q
test-db:       ## run migrations and API integration tests in disposable Postgres containers
	sh ./mvnw -Dtest=ApiTest test
infra-up:
	docker compose up -d
infra-down:
	docker compose down
