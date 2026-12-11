.PHONY: build m1
build:
	mvn -q -B package dependency:copy-dependencies
m1: build
	python3 test.py
.PHONY: m2
m2: build
	python3 test_delivery.py
.PHONY: m3
m3: build
	python3 test_delivery.py --drop-first

.PHONY: m4
m4: build
	python3 test_m4.py
	java -cp 'target/classes:target/dependency/*' tests/DiskFullCheck.java
