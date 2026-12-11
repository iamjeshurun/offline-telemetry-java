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
	mkdir -p target/m4-check
	javac -cp target/classes -d target/m4-check tests/DiskFullCheck.java
	java -cp 'target/m4-check:target/classes:target/dependency/*' DiskFullCheck
