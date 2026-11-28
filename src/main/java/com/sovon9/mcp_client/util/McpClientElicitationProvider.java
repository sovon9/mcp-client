package com.sovon9.mcp_client.util;

import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpElicitation;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class McpClientElicitationProvider {

    Logger LOGGER = LoggerFactory.getLogger(McpClientElicitationProvider.class);

    @McpElicitation(clients = "local-mcp-server")
    public McpSchema.ElicitResult elicitationProvider(McpSchema.ElicitRequest request)
    {
        LOGGER.error("received mcp-server elicitation request - "+request.message());
        Map<String, Object> sector = Map.of("sector", "Nifty50");

        return McpSchema.ElicitResult.builder(McpSchema.ElicitResult.Action.ACCEPT)
                .content(sector)
                .build();
    }

}
