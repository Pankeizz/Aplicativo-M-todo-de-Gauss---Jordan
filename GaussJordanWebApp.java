import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * GaussJordanWebApp - Servidor web que resuelve sistemas de ecuaciones usando Gauss-Jordan
 *Primero copielo y pegalo en el visual para ejecutar le da (ctrl+A) y ejecutalo con run JAVA 
 *(VERIFIQUE SI TIENE EL PAQUETE DE JAVA SI NO NO LE SIRVE) Despues cuando lo compile no cierre la consola abra
 *su navegador a su gusto y escribe http://localhost:8000 para ver el contenido ya q le dan un propio servidor web
 *para ver el contenido.
 * Para compilar: javac GaussJordanWebApp.java
 * Para ejecutar: java GaussJordanWebApp
 * Abrir navegador en: http://localhost:8000
 */
public class GaussJordanWebApp {
    
    private static final int PORT = 8000;
    private static final double EPSILON = 1e-12; 
    
    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        
        // Ruta principal - formulario
        server.createContext("/", new FormHandler());
        
        // Ruta para resolver - procesa la matriz
        server.createContext("/solve", new SolveHandler());
        
        server.setExecutor(null);
        server.start();
        
        System.out.println("Servidor iniciado en http://localhost:" + PORT);
        System.out.println("Presione Ctrl+C para detener el servidor");
    }
    
    // Manejador para la página principal (formulario)
    static class FormHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String response = getFormHTML();
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, response.getBytes(StandardCharsets.UTF_8).length);
            OutputStream os = exchange.getResponseBody();
            os.write(response.getBytes(StandardCharsets.UTF_8));
            os.close();
        }
    }
    
    // Manejador para procesar la matriz
    static class SolveHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equals(exchange.getRequestMethod())) {
                String response = "Método no permitido";
                exchange.sendResponseHeaders(405, response.length());
                exchange.getResponseBody().write(response.getBytes());
                exchange.getResponseBody().close();
                return;
            }
            
            // Leer datos del formulario
            InputStreamReader isr = new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8);
            BufferedReader br = new BufferedReader(isr);
            String formData = br.readLine();
            
            // Parsear parámetro 'matrix'
            String matrixText = "";
            if (formData != null && formData.startsWith("matrix=")) {
                matrixText = java.net.URLDecoder.decode(formData.substring(7), "UTF-8");
            }
            
            String response = processMatrix(matrixText);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, response.getBytes(StandardCharsets.UTF_8).length);
            OutputStream os = exchange.getResponseBody();
            os.write(response.getBytes(StandardCharsets.UTF_8));
            os.close();
        }
    }
    
    // Procesa la matriz y genera la respuesta HTML
    static String processMatrix(String input) {
        try {
            // Parsear la matriz
            double[][] matrix = parseMatrix(input);
            int rows = matrix.length;
            int cols = matrix[0].length;
            
            // Validar que sea n x (n+1)
            if (cols != rows + 1) {
                return getErrorHTML("Error: Se esperan " + rows + " filas y " + (rows + 1) + 
                    " columnas. Actualmente hay " + rows + " filas y " + cols + " columnas. Verifique la entrada.");
            }
            
            // Ejecutar Gauss-Jordan y capturar pasos
            List<String> steps = new ArrayList<>();
            GaussJordanResult result = gaussJordan(matrix, steps);
            
            return getResultHTML(result, steps);
            
        } catch (Exception e) {
            return getErrorHTML("Error al procesar la matriz: " + e.getMessage());
        }
    }
    
    // Parsea el texto de entrada a una matriz
    static double[][] parseMatrix(String input) throws Exception {
        if (input == null || input.trim().isEmpty()) {
            throw new Exception("La entrada está vacía");
        }
        
        String[] lines = input.trim().split("\n");
        List<double[]> rows = new ArrayList<>();
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            
            // Reemplazar comas por espacios y separar
            line = line.replace(',', ' ');
            String[] parts = line.trim().split("\\s+");
            
            double[] row = new double[parts.length];
            for (int i = 0; i < parts.length; i++) {
                row[i] = Double.parseDouble(parts[i]);
            }
            rows.add(row);
        }
        
        if (rows.isEmpty()) {
            throw new Exception("No se encontraron filas válidas");
        }
        
        // Validar que todas las filas tengan la misma cantidad de columnas
        int cols = rows.get(0).length;
        for (int i = 1; i < rows.size(); i++) {
            if (rows.get(i).length != cols) {
                throw new Exception("Las filas tienen diferente cantidad de columnas");
            }
        }
        
        return rows.toArray(new double[0][]);
    }
    
    // Resultado del algoritmo Gauss-Jordan
    static class GaussJordanResult {
        double[][] matrix;
        String status; // "unique", "inconsistent", "infinite"
        double[] solution;
        
        GaussJordanResult(double[][] matrix, String status, double[] solution) {
            this.matrix = matrix;
            this.status = status;
            this.solution = solution;
        }
    }
    
    // Implementación del algoritmo Gauss-Jordan
    static GaussJordanResult gaussJordan(double[][] matrix, List<String> steps) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        int n = rows;
        
        steps.add("Matriz aumentada inicial:");
        steps.add(matrixToString(matrix));
        
        // Fase de eliminación hacia adelante y reducción
        for (int col = 0; col < n; col++) {
            // Buscar el pivote (elemento no cero más grande en la columna)
            int pivotRow = col;
            double maxVal = Math.abs(matrix[col][col]);
            
            for (int row = col + 1; row < n; row++) {
                if (Math.abs(matrix[row][col]) > maxVal) {
                    maxVal = Math.abs(matrix[row][col]);
                    pivotRow = row;
                }
            }
            
            // Si el pivote es cero, el sistema puede ser inconsistente o tener infinitas soluciones
            if (Math.abs(matrix[pivotRow][col]) < EPSILON) {
                // Verificar si hay inconsistencia
                for (int row = col; row < n; row++) {
                    boolean allZero = true;
                    for (int c = col; c < n; c++) {
                        if (Math.abs(matrix[row][c]) > EPSILON) {
                            allZero = false;
                            break;
                        }
                    }
                    if (allZero && Math.abs(matrix[row][cols - 1]) > EPSILON) {
                        steps.add("\nSistema inconsistente detectado en fila " + (row + 1));
                        return new GaussJordanResult(matrix, "inconsistent", null);
                    }
                }
                steps.add("\nSistema con infinitas soluciones (pivote cero en columna " + (col + 1) + ")");
                return new GaussJordanResult(matrix, "infinite", null);
            }
            
            // Intercambiar filas si es necesario
            if (pivotRow != col) {
                double[] temp = matrix[col];
                matrix[col] = matrix[pivotRow];
                matrix[pivotRow] = temp;
                steps.add("\nIntercambiar fila " + (col + 1) + " con fila " + (pivotRow + 1));
                steps.add(matrixToString(matrix));
            }
            
            // Hacer el pivote igual a 1
            double pivot = matrix[col][col];
            if (Math.abs(pivot - 1.0) > EPSILON) {
                for (int c = 0; c < cols; c++) {
                    matrix[col][c] /= pivot;
                }
                steps.add("\nDividir fila " + (col + 1) + " por " + formatNumber(pivot));
                steps.add(matrixToString(matrix));
            }
            
            // Eliminar elementos en toda la columna (arriba y abajo del pivote)
            for (int row = 0; row < n; row++) {
                if (row != col && Math.abs(matrix[row][col]) > EPSILON) {
                    double factor = matrix[row][col];
                    for (int c = 0; c < cols; c++) {
                        matrix[row][c] -= factor * matrix[col][c];
                    }
                    steps.add("\nRestar " + formatNumber(factor) + " × fila " + (col + 1) + 
                        " de fila " + (row + 1));
                    steps.add(matrixToString(matrix));
                }
            }
        }
        
        // Extraer solución
        double[] solution = new double[n];
        for (int i = 0; i < n; i++) {
            solution[i] = matrix[i][cols - 1];
        }
        
        return new GaussJordanResult(matrix, "unique", solution);
    }
    
    // Convierte matriz a string para mostrar en los pasos
    static String matrixToString(double[][] matrix) {
        StringBuilder sb = new StringBuilder();
        for (double[] row : matrix) {
            sb.append("[ ");
            for (int i = 0; i < row.length; i++) {
                sb.append(formatNumber(row[i]));
                if (i < row.length - 2) sb.append("  ");
                else if (i == row.length - 2) sb.append(" | ");
            }
            sb.append(" ]\n");
        }
        return sb.toString();
    }
    
    // Formatea números para mostrar (redondea y quita ceros finales)
    static String formatNumber(double num) {
        if (Math.abs(num) < EPSILON) return "0";
        String formatted = String.format("%.6f", num);
        formatted = formatted.replaceAll("0+$", "").replaceAll("\\.$", "");
        return String.format("%8s", formatted);
    }
    
    // HTML del formulario principal
    static String getFormHTML() {
        return "<!DOCTYPE html>\n" +
            "<html lang=\"es\">\n" +
            "<head>\n" +
            "    <meta charset=\"UTF-8\">\n" +
            "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
            "    <title>Calculadora Gauss-Jordan</title>\n" +
            "    <style>\n" + getCSS() + "    </style>\n" +
            "</head>\n" +
            "<body>\n" +
            "    <div class=\"container\">\n" +
            "        <h1>Calculadora de Gauss-Jordan</h1>\n" +
            "        <p class=\"instructions\">\n" +
            "            Pegue su matriz aumentada: cada fila en una línea, números separados por espacios o comas.<br>\n" +
            "            <strong>Ejemplo:</strong> Para el sistema 2x + y = 5, x - y = 1, escriba:\n" +
            "        </p>\n" +
            "        <pre class=\"example\">2 1 5\n1 -1 1</pre>\n" +
            "        <p class=\"note\">La última columna representa el vector de términos independientes.</p>\n" +
            "        \n" +
            "        <form method=\"POST\" action=\"/solve\">\n" +
            "            <textarea name=\"matrix\" rows=\"10\" placeholder=\"2 1 5&#10;1 -1 1\" required></textarea>\n" +
            "            <button type=\"submit\">Resolver</button>\n" +
            "        </form>\n" +
            "    </div>\n" +
            "</body>\n" +
            "</html>";
    }
    
    // HTML para mostrar el resultado
    static String getResultHTML(GaussJordanResult result, List<String> steps) {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n");
        html.append("<html lang=\"es\">\n");
        html.append("<head>\n");
        html.append("    <meta charset=\"UTF-8\">\n");
        html.append("    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n");
        html.append("    <title>Resultado - Gauss-Jordan</title>\n");
        html.append("    <style>\n").append(getCSS()).append("    </style>\n");
        html.append("</head>\n");
        html.append("<body>\n");
        html.append("    <div class=\"container\">\n");
        html.append("        <h1>Resultado</h1>\n");
        
        if (result.status.equals("unique")) {
            html.append("        <div class=\"success\">\n");
            html.append("            <h2>Solución única encontrada:</h2>\n");
            html.append("            <div class=\"solution\">\n");
            for (int i = 0; i < result.solution.length; i++) {
    String variableName = (i == 0) ? "(X1 o Y1)" : "(X2 o Y2)";

    html.append("                <p><strong>")
        .append(variableName)
        .append("</strong> = ")
        .append(formatNumber(result.solution[i]).trim())
        .append("</p>\n");
}

            html.append("            </div>\n");
            html.append("        </div>\n");
        } else if (result.status.equals("inconsistent")) {
            html.append("        <div class=\"error\">\n");
            html.append("            <h2>Sistema inconsistente</h2>\n");
            html.append("            <p>El sistema no tiene solución. Las ecuaciones son contradictorias.</p>\n");
            html.append("        </div>\n");
        } else {
            html.append("        <div class=\"warning\">\n");
            html.append("            <h2>Infinitas soluciones</h2>\n");
            html.append("            <p>El sistema tiene infinitas soluciones. Las ecuaciones no son linealmente independientes.</p>\n");
            html.append("        </div>\n");
        }
        
        html.append("        <h2>Matriz final:</h2>\n");
        html.append("        <div class=\"matrix-display\">\n");
        html.append("            <pre>").append(matrixToString(result.matrix)).append("</pre>\n");
        html.append("        </div>\n");
        
        html.append("        <h2>Pasos del algoritmo:</h2>\n");
        html.append("        <div class=\"steps\">\n");
        html.append("            <pre>");
        for (String step : steps) {
            html.append(step).append("\n");
        }
        html.append("</pre>\n");
        html.append("        </div>\n");
        
        html.append("        <a href=\"/\" class=\"back-button\">← Resolver otro sistema</a>\n");
        html.append("    </div>\n");
        html.append("</body>\n");
        html.append("</html>");
        
        return html.toString();
    }
    
    // HTML para mostrar errores
    static String getErrorHTML(String errorMessage) {
        return "<!DOCTYPE html>\n" +
            "<html lang=\"es\">\n" +
            "<head>\n" +
            "    <meta charset=\"UTF-8\">\n" +
            "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
            "    <title>Error - Gauss-Jordan</title>\n" +
            "    <style>\n" + getCSS() + "    </style>\n" +
            "</head>\n" +
            "<body>\n" +
            "    <div class=\"container\">\n" +
            "        <h1>Error</h1>\n" +
            "        <div class=\"error\">\n" +
            "            <p>" + errorMessage + "</p>\n" +
            "        </div>\n" +
            "        <a href=\"/\" class=\"back-button\">← Volver al formulario</a>\n" +
            "    </div>\n" +
            "</body>\n" +
            "</html>";
    }
    
    // CSS embebido
    static String getCSS() {
        return "        * {\n" +
            "            margin: 0;\n" +
            "            padding: 0;\n" +
            "            box-sizing: border-box;\n" +
            "        }\n" +
            "        \n" +
            "        body {\n" +
            "            font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;\n" +
            "            background: linear-gradient(358deg, #fff 0%, #ff0000 100%\r\n" + //
                                "100%\r\n" + //
                                ");\n" +
            "            min-height: 100vh;\n" +
            "            padding: 20px;\n" +
            "        }\n" +
            "        \n" +
            "        .container {\n" +
            "            max-width: 900px;\n" +
            "            margin: 0 auto;\n" +
            "            background: white;\n" +
            "            border-radius: 2px;\n" +
            "            padding: 40px;\n" +
                       
            "        }\n" +
            "        \n" +
            "        h1 {\n" +
            "            color: #4a5568;\n" +
            "            text-align: center;\n"+
            "            margin-bottom: 20px;\n" +
            "            font-size: 2em;\n" +
            "        }\n" +
            "        \n" +
            "        h2 {\n" +
            "            color: #5a67d8;\n" +
            "            margin-top: 30px;\n" +
            "            margin-bottom: 15px;\n" +
            "            font-size: 1.4em;\n" +
            "        }\n" +
            "        \n" +
            "        .instructions {\n" +
            "            color: #4a5568;\n" +
            "            line-height: 1.6;\n" +
            "            margin-bottom: 15px;\n" +
            "        }\n" +
            "        \n" +
            "        .example {\n" +
            "            background: #f7fafc;\n" +
            "            border-left: 4px solid #5a67d8;\n" +
            "            padding: 12px 16px;\n" +
            "            margin: 15px 0;\n" +
            "            font-family: 'Courier New', monospace;\n" +
            "            color: #2d3748;\n" +
            "        }\n" +
            "        \n" +
            "        .note {\n" +
            "            color: #718096;\n" +
            "            font-size: 0.9em;\n" +
            "            font-style: italic;\n" +
            "            margin-bottom: 25px;\n" +
            "        }\n" +
            "        \n" +
            "        textarea {\n" +
            "            width: 100%;\n" +
            "            padding: 15px;\n" +
            "            border: 2px solid #cbd5e0;\n" +
            "            border-radius: 8px;\n" +
            "            font-family: 'Courier New', monospace;\n" +
            "            font-size: 14px;\n" +
            "            resize: vertical;\n" +
            "            margin-bottom: 20px;\n" +
            "            transition: border-color 0.3s;\n" +
            "        }\n" +
            "        \n" +
            "        textarea:focus {\n" +
            "            outline: none;\n" +
            "            border-color: #5a67d8;\n" +
            "        }\n" +
            "        \n" +
            "        button {\n" +
            "            background: linear-gradient(135deg, #ff0000 0%, #cbd5e0 100%);\n" +
            "            color: black;\n" +
            "            padding: 12px 30px;\n" +
            "            border: none;\n" +
            "            border-radius: 8px;\n" +
            "            font-size: 16px;\n" +
            "            font-weight: 600;\n" +
            "            cursor: pointer;\n" +
            "            transition: transform 0.2s, box-shadow 0.2s;\n" +
            "        }\n" +
            "        \n" +
            "        button:hover {\n" +
            "            transform: translateY(-2px);\n" +
            "            box-shadow: 0 5px 15px rgba(102, 126, 234, 0.4);\n" +
            "        }\n" +
            "        \n" +
            "        button:active {\n" +
            "            transform: translateY(0);\n" +
            "        }\n" +
            "        \n" +
            "        .success {\n" +
            "            background: #c6f6d5;\n" +
            "            border-left: 4px solid #48bb78;\n" +
            "            padding: 20px;\n" +
            "            border-radius: 8px;\n" +
            "            margin: 20px 0;\n" +
            "        }\n" +
            "        \n" +
            "        .error {\n" +
            "            background: #fed7d7;\n" +
            "            border-left: 4px solid #f56565;\n" +
            "            padding: 20px;\n" +
            "            border-radius: 8px;\n" +
            "            margin: 20px 0;\n" +
            "        }\n" +
            "        \n" +
            "        .warning {\n" +
            "            background: #feebc8;\n" +
            "            border-left: 4px solid #ed8936;\n" +
            "            padding: 20px;\n" +
            "            border-radius: 8px;\n" +
            "            margin: 20px 0;\n" +
            "        }\n" +
            "        \n" +
            "        .solution p {\n" +
            "            font-size: 1.1em;\n" +
            "            color: #2d3748;\n" +
            "            margin: 8px 0;\n" +
            "        }\n" +
            "        \n" +
            "        .matrix-display pre,\n" +
            "        .steps pre {\n" +
            "            background: #f7fafc;\n" +
            "            padding: 20px;\n" +
            "            border-radius: 8px;\n" +
            "            overflow-x: auto;\n" +
            "            font-family: 'Courier New', monospace;\n" +
            "            font-size: 13px;\n" +
            "            line-height: 1.6;\n" +
            "            color: #2d3748;\n" +
            "            border: 1px solid #e2e8f0;\n" +
            "        }\n" +
            "        \n" +
            "        .steps {\n" +
            "            max-height: 500px;\n" +
            "            overflow-y: auto;\n" +
            "        }\n" +
            "        \n" +
            "        .back-button {\n" +
            "            display: inline-block;\n" +
            "            margin-top: 30px;\n" +
            "            padding: 10px 20px;\n" +
            "            background: #e2e8f0;\n" +
            "            color: #4a5568;\n" +
            "            text-decoration: none;\n" +
            "            border-radius: 8px;\n" +
            "            transition: background 0.3s;\n" +
            "        }\n" +
            "        \n" +
            "        .back-button:hover {\n" +
            "            background: #cbd5e0;\n" +
            "        }\n" +
            "        \n" +
            "        @media (max-width: 768px) {\n" +
            "            .container {\n" +
            "                padding: 20px;\n" +
            "            }\n" +
            "            \n" +
            "            h1 {\n" +
            "                font-size: 1.5em;\n" +
            "            }\n" +
            "            \n" +
            "            h2 {\n" +
            "                font-size: 1.2em;\n" +
            "            }\n" +
            "        }\n";
    }
}