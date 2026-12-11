.PHONY: build m1
build:
	mvn -q -B package dependency:copy-dependencies
m1: build
	python3 test.py
