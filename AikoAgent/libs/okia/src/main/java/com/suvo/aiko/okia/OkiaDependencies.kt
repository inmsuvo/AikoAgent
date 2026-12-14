package com.suvo.aiko.okia

import com.suvo.aiko.okia.loop.AgentLoop
import com.suvo.aiko.okia.mcp.McpClient
import com.suvo.aiko.okia.protocol.ProtocolCompatMapper

interface OkiaDependencies {

    val agentLoop: AgentLoop

    val protocolMapper: ProtocolCompatMapper

    val mcpClient: McpClient
}
