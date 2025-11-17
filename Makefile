JAVAC = javac
JAR   = jar
JFLAGS = -g

SRC_DIR  = src/main/java
BIN_DIR  = target/classes
DIST_DIR = target

CLIENT_PKG_PATH = com/iss/client
SERVER_PKG_PATH = com/iss/server
PROXY_PKG_PATH = com/iss/proxy

CLIENT_MAIN = com.iss.client.Client
SERVER_MAIN = com.iss.server.ServerSimulator
PROXY_MAIN = com.iss.proxy.ProxyServer

CLIENT_JAR = $(DIST_DIR)/client.jar
SERVER_JAR = $(DIST_DIR)/server.jar
PROXY_JAR = $(DIST_DIR)/proxy.jar

SOURCES := $(shell find $(SRC_DIR) -name "*.java")

.NOTPARALLEL:

.PHONY: all client server clean

all: proxy client server

run:
	./run.sh

client: $(CLIENT_JAR)
server: $(SERVER_JAR)
proxy: 	$(PROXY_JAR)

$(BIN_DIR)/.compiled: $(SOURCES)
	@mkdir -p $(BIN_DIR)
	$(JAVAC) $(JFLAGS) -d $(BIN_DIR) -cp $(BIN_DIR) -sourcepath $(SRC_DIR) $(SOURCES)
	@touch $@

$(CLIENT_JAR): $(BIN_DIR)/.compiled
	@mkdir -p $(DIST_DIR)
	@echo "Main-Class: $(CLIENT_MAIN)" > manifest.client.tmp
	$(JAR) cfm $@ manifest.client.tmp -C $(BIN_DIR) .
	@rm -f manifest.client.tmp
	@echo "Built $@"

$(SERVER_JAR): $(BIN_DIR)/.compiled
	@mkdir -p $(DIST_DIR)
	@echo "Main-Class: $(SERVER_MAIN)" > manifest.server.tmp
	$(JAR) cfm $@ manifest.server.tmp -C $(BIN_DIR) .
	@rm -f manifest.server.tmp
	@echo "Built $@"

$(PROXY_JAR): $(BIN_DIR)/.compiled
	@mkdir -p $(DIST_DIR)
	@echo "Main-Class: $(PROXY_MAIN)" > manifest.proxy.tmp
	$(JAR) cfm $@ manifest.proxy.tmp -C $(BIN_DIR) .
	@rm -f manifest.proxy.tmp
	@echo "Built $@"

clean:
	rm -rf $(BIN_DIR) $(DIST_DIR)/*.jar
