# MCP Client — Elicitation Demo

A Spring AI MCP client demo that demonstrates **MCP elicitation**: the MCP server asks the client for additional information during an operation, and `McpClientElicitationProvider` supplies the answer.

This repository implements the **client side** of the flow. It is designed to run with the companion elicitation-enabled MCP server:

- [mcp-server elicitation branch](https://github.com/sovon9/mcp-server/tree/elicitation)

## What Elicitation Demonstrates

In this example:

1. The REST client calls `POST /chat` on this application.
2. Spring AI sends the prompt to Gemini.
3. Gemini may select a tool exposed by the MCP server.
4. The MCP server sends an elicitation request to the MCP client.
5. `McpClientElicitationProvider` handles the request and returns `Nifty50` as the requested `sector` value.
6. The server continues tool execution using that value and returns the result to Gemini.

The key implementation is:

```text
src/main/java/com/sovon9/mcp_client/util/McpClientElicitationProvider.java
```

## Architecture

```text
Developer / curl
      |
      | POST /chat
      v
MCPChatClientController
      |
      | ChatClient prompt
      v
Google Gemini model
      |
      | Tool call
      v
MCP Client (Spring AI)
      |
      | Streamable HTTP /mcp
      v
MCP Server
      |
      | ElicitRequest
      v
McpClientElicitationProvider
      |
      | ElicitResult ACCEPT + sector=Nifty50
      v
MCP Server continues tool execution
```

## Technology Stack

- Java 17
- Spring Boot 4.0.7
- Spring AI 2.0.1
- Google Gemini via Spring AI Google GenAI
- Spring AI MCP client
- Streamable HTTP MCP transport
- Maven Wrapper

## Key Source Files

| File | Purpose |
| --- | --- |
| `McpClientApplication.java` | Spring Boot application entry point |
| `MCPChatClientController.java` | Exposes `POST /chat` and configures the `ChatClient` |
| `McpClientElicitationProvider.java` | Handles MCP elicitation requests from the server |
| `application.properties` | Configures Gemini, logging, and the MCP server connection |
| `pom.xml` | Defines Spring Boot, Spring AI, and Gemini dependencies |

## Elicitation Handler

The handler is annotated with `@McpElicitation` and bound to the MCP client connection named `local-mcp-server`:

```java
@McpElicitation(clients = "local-mcp-server")
public McpSchema.ElicitResult elicitationProvider(McpSchema.ElicitRequest request) {
    LOGGER.error("received mcp-server elicitation request - " + request.message());

    Map<String, Object> sector = Map.of("sector", "Nifty50");

    return McpSchema.ElicitResult.builder(McpSchema.ElicitResult.Action.ACCEPT)
            .content(sector)
            .build();
}
```

### How It Works

- `@Component` registers the provider in the Spring application context.
- `@McpElicitation(clients = "local-mcp-server")` routes elicitation messages from that configured MCP connection to this method.
- `ElicitRequest.message()` contains the question or instruction sent by the MCP server.
- `Map.of("sector", "Nifty50")` creates the elicitation response content.
- `Action.ACCEPT` tells the server that the user/client supplied and accepted the requested information.
- `ElicitResult` is sent back to the server as the elicitation result.

> Current demo behavior is fixed: it always accepts the request and returns `sector = Nifty50`. This provider is intended as a starting point; a real application could validate the request, prompt a UI or human user, or return multiple values dynamically.

## MCP Client Configuration

`application.properties` connects this application to the MCP server on port `8081`:

```properties
spring.ai.mcp.client.streamable-http.connections.local-mcp-server.url=http://localhost:8081
spring.ai.mcp.client.streamable-http.connections.local-mcp-server.endpoint=/mcp
```

The connection name `local-mcp-server` must match:

```java
@McpElicitation(clients = "local-mcp-server")
```

The MCP server therefore does not need to know the Java method name; Spring routes the elicitation by the configured client connection name.

## Chat Endpoint

`MCPChatClientController` exposes:

```text
POST /chat
Content-Type: text/plain
```

The prompt is passed as the raw request body. The controller creates a `ChatClient`, adds the Spring AI logging advisor, and exposes tools discovered from the MCP server:

```java
chatClient = builder
        .defaultAdvisors(new SimpleLoggerAdvisor())
        .defaultTools(toolCallbackProvider)
        .build();
```

## Prerequisites

- JDK 17 or later
- Maven (the Maven Wrapper is included, so a separate Maven installation is not required)
- A Google Gemini API key
- The companion MCP server running on `http://localhost:8081`

## Start the Elicitation MCP Server

Clone and run the companion server from its `elicitation` branch. In the server repository:

```bash
git checkout elicitation
./mvnw spring-boot:run
```

For exact server configuration and dependencies, refer to the [elicitation server branch](https://github.com/sovon9/mcp-server/tree/elicitation).

## Run the MCP Client

Set the Gemini API key:

```bash
export GEMINI_API_KEY="your-api-key"
```

Run the client:

```bash
./mvnw spring-boot:run
```

The client starts on port `8080` by default.

## Try the Demo

Send a prompt that causes Gemini to call the elicitation-capable MCP tool:

```bash
curl --request POST 'http://localhost:8080/chat' \
  --header 'Content-Type: text/plain' \
  --data 'what is the market mood today?'
```

During the exchange, the application log should contain a message such as:

```text
received mcp-server elicitation request - <server elicitation message>
```

The provider then returns:

```json
{
  "sector": "Nifty50"
}
```

## Request Sequence

1. The REST request enters `MCPChatClientController.chatMessage()`.
2. The raw message is passed to `ChatClient.prompt().user(message)`.
3. Gemini evaluates the prompt and available MCP tools.
4. Gemini invokes the appropriate server tool.
5. The MCP server determines that more information is required.
6. The server sends an MCP elicitation request to this client.
7. Spring AI dispatches the request to `McpClientElicitationProvider` because the connection matches `local-mcp-server`.
8. The provider accepts and returns `{"sector":"Nifty50"}`.
9. The MCP server continues processing with that data.
10. The final tool/model response is returned as the HTTP response body.

## Environment Variables

| Variable | Required | Purpose |
| --- | --- | --- |
| `GEMINI_API_KEY` | Yes | Google Gemini authentication key |

The API key is configured in `application.properties`:

```properties
spring.ai.google.genai.api-key=${GEMINI_API_KEY}
spring.ai.google.genai.chat.model=gemini-3.5-flash-lite
```

## Build and Test

Compile and run tests:

```bash
./mvnw clean test
```

Create the executable artifact:

```bash
./mvnw clean package
java -jar target/mcp-client-0.0.1-SNAPSHOT.jar
```

## Debugging Elicitation

This project enables Spring debug logging:

```properties
logging.level.org.springframework=DEBUG
```

Look for:

- MCP client connection initialization
- MCP tool discovery
- Tool calls made by Gemini
- Incoming `ElicitRequest` values
- Outgoing `ElicitResult` values
- HTTP communication with `http://localhost:8081/mcp`

If elicitation is not invoked, verify:

1. The MCP server is running on port `8081`.
2. `/mcp` is the correct server endpoint.
3. The server exposes a tool that requires elicitation.
4. The Gemini prompt causes tool selection.
5. The `@McpElicitation(clients = "...")` client name exactly matches `application.properties`.

## Extending the Provider

A production-ready provider might:

- Read values from `ElicitRequest.requestedSchema()` rather than hardcoding a response.
- Prompt a human through a web UI or form.
- Validate user input before returning `ACCEPT`.
- Return `DECLINE` or `CANCEL` when the required information is unavailable.
- Use a per-session elicitation context instead of a fixed value.
- Log with an appropriate level (`INFO` or `DEBUG`) rather than `ERROR`.

Example structure:

```java
if (/* information unavailable */) {
    return McpSchema.ElicitResult.builder(McpSchema.ElicitResult.Action.DECLINE)
            .build();
}

return McpSchema.ElicitResult.builder(McpSchema.ElicitResult.Action.ACCEPT)
        .content(Map.of("sector", resolvedSector))
        .build();
```

## Scope of This Branch

This branch focuses only on the client-side elicitation implementation:

- It registers `McpClientElicitationProvider` as a Spring component.
- It binds the provider to `local-mcp-server`.
- It accepts elicitation requests and supplies `Nifty50` as `sector`.
- It leaves server-side elicitation creation and tool behavior in the companion `mcp-server` elicitation branch.
