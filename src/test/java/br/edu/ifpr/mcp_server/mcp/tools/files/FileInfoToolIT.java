package br.edu.ifpr.mcp_server.mcp.tools.files;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.edu.ifpr.mcp_server.mcp.utils.McpConsts;
import br.edu.ifpr.mcp_server.services.files.FileInfo;
import br.edu.ifpr.mcp_server.services.files.FileInfoService;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;

/**
 * Testes de integração da ferramenta MCP {@link FileInfoTool}.
 * <p>
 * Valida o contrato JSON-RPC (argumentos de entrada, validação de diretório
 * autorizado, formatação do relatório e tratamento de erros) simulando a camada
 * de serviço com Mockito, seguindo o padrão do projeto.
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class FileInfoToolIT {

   private static final String PROP_FILES_ROOT = "mcp.files.root";

   @Mock
   private FileInfoService service;

   @Mock
   private McpSyncServerExchange exchange;

   @TempDir
   Path tempAuthDir;

   private FileInfoTool tool;
   private String previousFilesRoot;

   @BeforeEach
   void setUp() {
      // Salva a propriedade anterior (se existir) e aponta o diretório autorizado para o @TempDir
      previousFilesRoot = System.getProperty(PROP_FILES_ROOT);
      System.setProperty(PROP_FILES_ROOT, tempAuthDir.toAbsolutePath().toString());

      tool = new FileInfoTool(service);
   }

   @AfterEach
   void tearDown() {
      // Restaura o ambiente original após cada teste
      if (previousFilesRoot == null) {
         System.clearProperty(PROP_FILES_ROOT);
      } else {
         System.setProperty(PROP_FILES_ROOT, previousFilesRoot);
      }
   }

   @Test
   @DisplayName("Deve retornar relatório formatado quando o arquivo for válido")
   void testGetFileInfoSuccess() throws Exception {
      // Arrange
      Path expectedPath = tempAuthDir.resolve("relatorio.pdf").toAbsolutePath().normalize();
      FileInfo mockInfo = new FileInfo(
            "relatorio.pdf",
            expectedPath.toString(),
            2048L,
            "2.00 KB",
            ".pdf",
            "08/12/2026 20:00:00",
            true,
            true
      );

      when(service.getFileInfo(expectedPath)).thenReturn(mockInfo);

      Map<String, Object> args = Map.of(McpConsts.FIT_ATTR_FILE_PATH, "relatorio.pdf");
      CallToolRequest request = CallToolRequest.builder(McpConsts.FIT_TOOL_NAME)
                                               .arguments(args)
                                               .build();

      // Act
      CallToolResult result = tool.run(exchange, request);

      // Assert
      verify(service).getFileInfo(expectedPath);
      assertFalse(result.isError());

      String text = ((TextContent) result.content().get(0)).text();
      assertTrue(text.contains("relatorio.pdf"));
      assertTrue(text.contains("2.00 KB"));
      assertTrue(text.contains(".pdf"));
      assertTrue(text.contains("Permissão de leitura: Sim"));
   }

   @Test
   @DisplayName("Deve retornar erro quando o parâmetro filePath não for informado")
   void testReturnErrorWhenFilePathIsMissing() {
      CallToolRequest request = CallToolRequest.builder(McpConsts.FIT_TOOL_NAME)
                                               .arguments(Map.of())
                                               .build();

      CallToolResult result = tool.run(exchange, request);

      assertTrue(result.isError());
      String text = ((TextContent) result.content().get(0)).text();
      assertTrue(text.contains("obrigatório"));
   }

   @Test
   @DisplayName("Deve bloquear tentativa de acesso fora do diretório autorizado (Path Traversal)")
   void testReturnErrorWhenPathIsOutsideAuthorizedDir() {
      Map<String, Object> args = Map.of(McpConsts.FIT_ATTR_FILE_PATH, "../../arquivo-secreto.txt");
      CallToolRequest request = CallToolRequest.builder(McpConsts.FIT_TOOL_NAME)
                                               .arguments(args)
                                               .build();

      CallToolResult result = tool.run(exchange, request);

      assertTrue(result.isError());
      String text = ((TextContent) result.content().get(0)).text();
      assertTrue(text.contains("Acesso negado"));
   }

   @Test
   @DisplayName("Deve retornar erro quando o serviço lançar exceção")
   void testReturnErrorWhenServiceFails() throws Exception {
      when(service.getFileInfo(any(Path.class)))
            .thenThrow(new IllegalArgumentException("Arquivo não encontrado"));

      Map<String, Object> args = Map.of(McpConsts.FIT_ATTR_FILE_PATH, "inexistente.txt");
      CallToolRequest request = CallToolRequest.builder(McpConsts.FIT_TOOL_NAME)
                                               .arguments(args)
                                               .build();

      CallToolResult result = tool.run(exchange, request);

      assertTrue(result.isError());
      String text = ((TextContent) result.content().get(0)).text();
      assertTrue(text.contains("Arquivo não encontrado"));
   }
}