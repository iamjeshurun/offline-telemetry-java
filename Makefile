.PHONY: build m1
build:
	mvn -q -B package dependency:copy-dependencies
m1: build
	python3 test.py
.PHONY: m2
m2: build
	python3 test_delivery.py
