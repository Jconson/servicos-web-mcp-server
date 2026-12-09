package br.edu.ifpr.mcp_server.mcp.tools.files;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import br.edu.ifpr.mcp_server.mcp.utils.McpConsts;
import br.edu.ifpr.mcp_server.mcp.utils.McpToolDefinition;
import br.edu.ifpr.mcp_server.services.files.AuthPathService;
import br.edu.ifpr.mcp_server.services.files.FileInfo;
import br.edu.ifpr.mcp_server.services.files.FileInfoService;
import br.edu.ifpr.mcp_server.utils.json.schema.SchemaLoader;
import io.modelcontextprotocol.server.McpServer.SingleSessionSyncSpecification;
import io.modelcontextprotocol.server.McpServer.SyncSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;

/**
 * Ferramenta MCP responsável por expor os metadados de um arquivo específico
 * (tamanho formatado, extensão, última modificação e permissões de leitura/escrita).
 * <p>
 * Segue o padrão do projeto: separa a camada de protocolo MCP (esta classe)
 * da lógica de negócio ({@link FileInfoService}), aplicando Injeção de Dependência
 * e o Princípio da Responsabilidade Única (SRP).
 * </p>
 */
public class FileInfoTool implements McpToolDefinition {

   private static final Logger LOG = LoggerFactory.getLogger(FileInfoTool.class);

   // Caminho do arquivo JSON Schema que define os parâmetros aceitos por esta ferramenta
   private static final String JSON_SCHEMA = "/json-schemas/file-info.schema.json";

   // Serviço de negócio injetado via construtor (baixo acoplamento)
   private final FileInfoService service;

   /**
    * Construtor que recebe o serviço de informações de arquivo.
    *
    * @param service Instância de {@link FileInfoService} usada para inspecionar o arquivo.
    */
   public FileInfoTool(FileInfoService service) {
      this.service = service;
   }

   /**
    * Registra a ferramenta no servidor MCP, vinculando seu nome, descrição,
    * esquema de entrada (JSON Schema) e o método executor ({@code this::run}).
    */
   @Override
   public void register(SyncSpecification<SingleSessionSyncSpecification> mcp)
               throws Exception {
      // Carrega o contrato JSON-RPC de entrada a partir dos resources do projeto
      Map<String, Object> inputSchema = SchemaLoader.readFromFile(JSON_SCHEMA);

      Tool tool = Tool.builder(McpConsts.FIT_TOOL_NAME, inputSchema)
                      .title("Informações do Arquivo")
                      .description("Retorna metadados de um arquivo dentro do " +
                                   "diretório autorizado: tamanho formatado " +
                                   "(B/KB/MB/GB), extensão, data da última " +
                                   "modificação e permissões de leitura/escrita.")
                      .build();

      SyncToolSpecification toolSpec = SyncToolSpecification.builder()
                                                            .tool(tool)
                                                            .callHandler(this::run)
                                                            .build();

      mcp.tools(toolSpec);
   }

   /**
    * Executa a ferramenta quando chamada por um cliente MCP (Cliente Java, Claude Desktop ou Inspector).
    */
   @Override
   public CallToolResult run(McpSyncServerExchange exchange,
                             CallToolRequest request) {
      try {
         // 1. Recupera o argumento "filePath" enviado na requisição JSON-RPC
         Map<String, Object> args = request.arguments();
         String rawFilePath = args != null
                              ? (String) args.get(McpConsts.FIT_ATTR_FILE_PATH)
                              : null;

         if (rawFilePath == null || rawFilePath.trim().isEmpty()) {
            return createResult("O parâmetro 'filePath' é obrigatório.", true);
         }

         // 2. Resolve o caminho garantindo que esteja dentro do diretório autorizado
         Path resolvedPath = resolveAuthorizedPath(rawFilePath.trim());

         LOG.info("Obtendo informações do arquivo: [{}]", resolvedPath);

         // 3. Delega a coleta de dados para a camada de serviço
         FileInfo info = service.getFileInfo(resolvedPath);

         // 4. Formata o relatório amigável e retorna com isError = false
         String report = formatReport(info);
         return createResult(report, false);
      }
      catch (Exception ex) {
         LOG.warn("Falha na ferramenta '" + McpConsts.FIT_TOOL_NAME + "'", ex);
         return createResult("Não foi possível obter informações do arquivo: " +
                             ex.getMessage(), true);
      }
   }

   /**
    * Resolve o caminho informado (relativo ou absoluto) e valida se ele permanece
    * dentro do diretório autorizado pelo servidor, evitando acesso indevido (Path Traversal).
    */
   private Path resolveAuthorizedPath(String rawFilePath) {
      Path authDir = Paths.get(AuthPathService.authPath()).toAbsolutePath().normalize();
      Path inputPath = Paths.get(rawFilePath);

      // Se o caminho for relativo, resolve a partir do diretório autorizado
      Path resolved = inputPath.isAbsolute()
                      ? inputPath.toAbsolutePath().normalize()
                      : authDir.resolve(inputPath).normalize();

      // Bloqueia tentativas de sair do diretório autorizado (ex: "../../Windows")
      if (!resolved.startsWith(authDir)) {
         throw new SecurityException("Acesso negado: o arquivo está fora do diretório autorizado (" + authDir + ").");
      }

      return resolved;
   }

   /**
    * Monta a string de saída formatada com todos os metadados coletados.
    */
   private String formatReport(FileInfo info) {
      return String.format(
            "Informações do Arquivo:%n" +
            "- Nome: %s%n" +
            "- Caminho: %s%n" +
            "- Tamanho: %s (%d bytes)%n" +
            "- Extensão: %s%n" +
            "- Última modificação: %s%n" +
            "- Permissão de leitura: %s%n" +
            "- Permissão de escrita: %s",
            info.fileName(),
            info.absolutePath(),
            info.formattedSize(),
            info.sizeInBytes(),
            info.extension(),
            info.lastModified(),
            info.readable() ? "Sim" : "Não",
            info.writable() ? "Sim" : "Não"
      );
   }

   /**
    * Padroniza o objeto de resposta MCP ({@link CallToolResult}) para sucesso ou erro.
    */
   private CallToolResult createResult(String message, boolean isError) {
      String msg = message == null || message.trim().isEmpty()
                   ? "Erro desconhecido ao obter informações do arquivo."
                   : message;
      TextContent textContent = TextContent.builder(msg).build();

      return CallToolResult.builder()
                           .content(List.of(textContent))
                           .isError(isError)
                           .build();
   }
}