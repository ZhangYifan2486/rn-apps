package com.example.javacustom.service;

import com.example.javacustom.dto.AgentChatRequest;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;
import org.springframework.util.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 处理 AI 助手对话中上传的附件：
 * <ul>
 *     <li>图片：校验格式后转换为 Spring AI Media，随 UserMessage 以多模态方式发送给模型；</li>
 *     <li>表格（xlsx / csv）：在服务端解析为文本数据，附加到用户消息上下文中供模型分析。</li>
 * </ul>
 */
@Slf4j
@Service
public class AgentAttachmentService {

    public static final int MAX_ATTACHMENTS = 4;
    public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    public static final long MAX_TOTAL_BYTES = 12L * 1024 * 1024;

    private static final int MAX_TABLE_ROWS = 100;
    private static final int MAX_TABLE_COLS = 30;
    private static final int MAX_TABLE_CHARS = 12000;
    private static final int MAX_SHEETS = 3;
    private static final long MAX_ZIP_ENTRY_BYTES = 5L * 1024 * 1024;
    private static final long MAX_ZIP_TOTAL_BYTES = 12L * 1024 * 1024;

    public ProcessedAttachments process(List<AgentChatRequest.Attachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return ProcessedAttachments.empty();
        }
        if (attachments.size() > MAX_ATTACHMENTS) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "单次最多上传 " + MAX_ATTACHMENTS + " 个附件");
        }

        long totalBytes = 0;
        List<Media> images = new ArrayList<>();
        List<String> imageNames = new ArrayList<>();
        StringBuilder tableContext = new StringBuilder();

        for (AgentChatRequest.Attachment attachment : attachments) {
            if (attachment == null) {
                continue;
            }
            String name = StringUtils.hasText(attachment.getName()) ? attachment.getName().trim() : "未命名附件";
            if (name.length() > 120) {
                name = name.substring(0, 120);
            }
            byte[] bytes = decodeBase64(attachment.getData(), name);
            if (bytes.length == 0) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "附件「" + name + "」内容为空");
            }
            if (bytes.length > MAX_FILE_BYTES) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "附件「" + name + "」不能超过 5 MB");
            }
            totalBytes += bytes.length;
            if (totalBytes > MAX_TOTAL_BYTES) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "单次上传附件总大小不能超过 12 MB");
            }

            String kind = resolveKind(attachment, name);
            if ("image".equals(kind)) {
                String mime = detectImageMime(bytes, name);
                Media media = Media.builder()
                        .mimeType(MimeTypeUtils.parseMimeType(mime))
                        .data(bytes)
                        .name(name)
                        .build();
                images.add(media);
                imageNames.add(name);
            } else {
                if (tableContext.length() >= MAX_TABLE_CHARS) {
                    tableContext.append("\n（附件较多，其余表格内容已省略）\n");
                    break;
                }
                String tableText = parseSpreadsheet(name, bytes);
                tableContext.append("\n\n--- 用户上传的表格：").append(name).append(" ---\n")
                        .append(tableText)
                        .append("\n--- 表格结束 ---\n");
            }
        }

        if (images.isEmpty() && tableContext.length() == 0) {
            return ProcessedAttachments.empty();
        }
        String table = tableContext.toString();
        if (table.length() > MAX_TABLE_CHARS + 400) {
            table = table.substring(0, MAX_TABLE_CHARS + 400) + "\n（表格内容过长，已截断）\n";
        }
        return new ProcessedAttachments(images, imageNames, table);
    }

    private String resolveKind(AgentChatRequest.Attachment attachment, String name) {
        String kind = attachment.getKind() == null ? "" : attachment.getKind().trim().toLowerCase();
        String lowerName = name.toLowerCase();
        if (kind.contains("image") || kind.contains("图片")
                || lowerName.matches(".*\\.(png|jpg|jpeg|webp|gif)$")) {
            return "image";
        }
        if (kind.contains("sheet") || kind.contains("table") || kind.contains("excel") || kind.contains("表格")
                || lowerName.matches(".*\\.(xlsx|xls|csv|tsv)$")) {
            return "spreadsheet";
        }
        String mime = attachment.getMimeType() == null ? "" : attachment.getMimeType().toLowerCase();
        if (mime.startsWith("image/")) {
            return "image";
        }
        if (mime.contains("spreadsheet") || mime.contains("excel") || mime.contains("csv")) {
            return "spreadsheet";
        }
        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                "不支持的附件类型「" + name + "」，仅支持图片（PNG/JPG/WEBP/GIF）或表格（XLSX/CSV）");
    }

    private byte[] decodeBase64(String data, String name) {
        if (!StringUtils.hasText(data)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "附件「" + name + "」内容为空");
        }
        String payload = data.trim();
        int comma = payload.indexOf(',');
        if (payload.startsWith("data:") && comma > 0) {
            payload = payload.substring(comma + 1);
        }
        payload = payload.replaceAll("\\s", "");
        try {
            return Base64.getDecoder().decode(payload);
        } catch (IllegalArgumentException e) {
            try {
                return Base64.getUrlDecoder().decode(payload);
            } catch (IllegalArgumentException ex) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "附件「" + name + "」数据格式无效");
            }
        }
    }

    private String detectImageMime(byte[] content, String name) {
        if (content.length >= 8
                && (content[0] & 0xFF) == 0x89 && content[1] == 0x50 && content[2] == 0x4E && content[3] == 0x47
                && content[4] == 0x0D && content[5] == 0x0A && content[6] == 0x1A && content[7] == 0x0A) {
            return "image/png";
        }
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8 && (content[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (content.length >= 6) {
            String signature = new String(content, 0, 6, StandardCharsets.US_ASCII);
            if ("GIF87a".equals(signature) || "GIF89a".equals(signature)) {
                return "image/gif";
            }
        }
        if (content.length >= 12) {
            String riff = new String(content, 0, 4, StandardCharsets.US_ASCII);
            String webp = new String(content, 8, 4, StandardCharsets.US_ASCII);
            if ("RIFF".equals(riff) && "WEBP".equals(webp)) {
                return "image/webp";
            }
        }
        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                "附件「" + name + "」不是有效的图片，仅支持 PNG、JPG、WEBP、GIF 格式");
    }

    private String parseSpreadsheet(String name, byte[] bytes) {
        String lower = name.toLowerCase();
        try {
            if (lower.endsWith(".xls") || isOle2(bytes)) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                        "暂不支持旧版 .xls 表格「" + name + "」，请另存为 .xlsx 或 .csv 后上传");
            }
            if (lower.endsWith(".csv") || lower.endsWith(".tsv")) {
                return parseDelimited(name, bytes);
            }
            if (lower.endsWith(".xlsx") || isZip(bytes)) {
                return parseXlsx(name, bytes);
            }
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "仅支持 .xlsx 或 .csv 格式的表格（附件：" + name + "）");
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("解析表格附件失败 | name={}", name, e);
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "表格「" + name + "」解析失败，请确认为有效的 .xlsx 或 .csv 文件");
        }
    }

    private boolean isZip(byte[] bytes) {
        return bytes.length >= 4
                && bytes[0] == 0x50 && bytes[1] == 0x4B
                && (bytes[2] == 0x03 || bytes[2] == 0x05 || bytes[2] == 0x07)
                && (bytes[3] == 0x04 || bytes[3] == 0x06 || bytes[3] == 0x08);
    }

    private boolean isOle2(byte[] bytes) {
        return bytes.length >= 8
                && (bytes[0] & 0xFF) == 0xD0 && (bytes[1] & 0xFF) == 0xCF
                && (bytes[2] & 0xFF) == 0x11 && (bytes[3] & 0xFF) == 0xE0
                && (bytes[4] & 0xFF) == 0xA1 && (bytes[5] & 0xFF) == 0xB1
                && (bytes[6] & 0xFF) == 0x1A && (bytes[7] & 0xFF) == 0xE1;
    }

    private String parseDelimited(String name, byte[] bytes) {
        String text = decodeText(bytes);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        String[] lines = text.split("\\r?\\n", -1);
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (String line : lines) {
            if (count == 0 && line.isBlank()) {
                continue;
            }
            if (count >= MAX_TABLE_ROWS) {
                out.append("（仅展示前 ").append(MAX_TABLE_ROWS).append(" 行）\n");
                break;
            }
            String safeLine = line.length() > 2000 ? line.substring(0, 2000) + "…" : line;
            if (out.length() + safeLine.length() > MAX_TABLE_CHARS) {
                out.append("（内容过长，已截断）\n");
                break;
            }
            out.append(safeLine).append('\n');
            count++;
        }
        if (count == 0) {
            return "（空表格）";
        }
        return out.toString();
    }

    private String decodeText(byte[] bytes) {
        try {
            CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return decoder.decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("GB18030"));
        }
    }

    private String parseXlsx(String name, byte[] bytes) throws Exception {
        Map<String, byte[]> entries = readXlsxEntries(bytes);
        List<String> sharedStrings = parseSharedStrings(entries.get("xl/sharedStrings.xml"));
        List<String> sheetEntries = entries.keySet().stream()
                .filter(key -> key.matches("xl/worksheets/sheet\\d+\\.xml"))
                .sorted(Comparator.comparingInt(this::sheetNumber))
                .limit(MAX_SHEETS)
                .toList();
        if (sheetEntries.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "表格「" + name + "」中未找到工作表");
        }
        StringBuilder out = new StringBuilder();
        int index = 0;
        for (String sheetEntry : sheetEntries) {
            index++;
            String sheetText = parseSheet(entries.get(sheetEntry), sharedStrings);
            out.append("【工作表").append(index).append("】\n").append(sheetText).append('\n');
            if (out.length() >= MAX_TABLE_CHARS) {
                break;
            }
        }
        return out.toString();
    }

    private int sheetNumber(String entryName) {
        String digits = entryName.replaceAll("\\D+", "");
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return Integer.MAX_VALUE;
        }
    }

    private Map<String, byte[]> readXlsxEntries(byte[] bytes) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        long total = 0;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();
                boolean needed = "xl/sharedStrings.xml".equals(entryName)
                        || entryName.matches("xl/worksheets/sheet\\d+\\.xml");
                if (!needed) {
                    zis.closeEntry();
                    continue;
                }
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                long entrySize = 0;
                while ((read = zis.read(buffer)) != -1) {
                    entrySize += read;
                    total += read;
                    if (entrySize > MAX_ZIP_ENTRY_BYTES || total > MAX_ZIP_TOTAL_BYTES) {
                        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "表格内容过大，无法解析");
                    }
                    bos.write(buffer, 0, read);
                }
                entries.put(entryName, bos.toByteArray());
                zis.closeEntry();
            }
        }
        return entries;
    }

    private List<String> parseSharedStrings(byte[] xml) throws Exception {
        List<String> values = new ArrayList<>();
        if (xml == null || xml.length == 0) {
            return values;
        }
        Document doc = parseXml(xml);
        NodeList items = doc.getElementsByTagName("si");
        for (int i = 0; i < items.getLength(); i++) {
            Element item = (Element) items.item(i);
            NodeList textNodes = item.getElementsByTagName("t");
            StringBuilder text = new StringBuilder();
            for (int j = 0; j < textNodes.getLength(); j++) {
                text.append(textNodes.item(j).getTextContent());
            }
            values.add(text.toString());
        }
        return values;
    }

    private String parseSheet(byte[] xml, List<String> sharedStrings) throws Exception {
        Document doc = parseXml(xml);
        NodeList rows = doc.getElementsByTagName("row");
        StringBuilder out = new StringBuilder();
        int rowCount = 0;
        for (int r = 0; r < rows.getLength(); r++) {
            Element row = (Element) rows.item(r);
            if (rowCount >= MAX_TABLE_ROWS) {
                out.append("（仅展示前 ").append(MAX_TABLE_ROWS).append(" 行）\n");
                break;
            }
            NodeList cells = row.getElementsByTagName("c");
            Map<Integer, String> cellValues = new TreeMap<>();
            int maxCol = -1;
            for (int c = 0; c < cells.getLength(); c++) {
                Element cell = (Element) cells.item(c);
                int col = columnIndex(cell.getAttribute("r"));
                if (col < 0) {
                    col = c;
                }
                if (col >= MAX_TABLE_COLS) {
                    continue;
                }
                String value = readCellValue(cell, sharedStrings);
                if (value == null) {
                    value = "";
                }
                value = value.replaceAll("[\\r\\n\\t]+", " ").trim();
                if (value.length() > 300) {
                    value = value.substring(0, 300) + "…";
                }
                cellValues.put(col, value);
                maxCol = Math.max(maxCol, col);
            }
            if (maxCol < 0) {
                continue;
            }
            StringBuilder line = new StringBuilder();
            for (int col = 0; col <= maxCol; col++) {
                if (col > 0) {
                    line.append('\t');
                }
                line.append(cellValues.getOrDefault(col, ""));
            }
            if (out.length() + line.length() > MAX_TABLE_CHARS) {
                out.append("（内容过长，已截断）\n");
                break;
            }
            out.append(line).append('\n');
            rowCount++;
        }
        if (rowCount == 0) {
            return "（空工作表）";
        }
        return out.toString();
    }

    private String readCellValue(Element cell, List<String> sharedStrings) {
        String type = cell.getAttribute("t");
        if ("s".equals(type)) {
            String indexText = childText(cell, "v");
            try {
                int index = Integer.parseInt(indexText == null ? "" : indexText.trim());
                return index >= 0 && index < sharedStrings.size() ? sharedStrings.get(index) : "";
            } catch (NumberFormatException e) {
                return "";
            }
        }
        if ("inlineStr".equals(type)) {
            NodeList textNodes = cell.getElementsByTagName("t");
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < textNodes.getLength(); i++) {
                text.append(textNodes.item(i).getTextContent());
            }
            return text.toString();
        }
        String value = childText(cell, "v");
        if ("b".equals(type)) {
            return "1".equals(value == null ? "" : value.trim()) ? "TRUE" : "FALSE";
        }
        return value == null ? "" : value;
    }

    private String childText(Element parent, String tag) {
        NodeList children = parent.getElementsByTagName(tag);
        return children.getLength() == 0 ? null : children.item(0).getTextContent();
    }

    private int columnIndex(String ref) {
        if (!StringUtils.hasText(ref)) {
            return -1;
        }
        int index = 0;
        boolean found = false;
        for (int i = 0; i < ref.length(); i++) {
            char ch = Character.toUpperCase(ref.charAt(i));
            if (ch >= 'A' && ch <= 'Z') {
                index = index * 26 + (ch - 'A' + 1);
                found = true;
            } else {
                break;
            }
        }
        return found ? index - 1 : -1;
    }

    private Document parseXml(byte[] xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(xml));
    }

    @Getter
    public static class ProcessedAttachments {
        private final List<Media> images;
        private final List<String> imageNames;
        private final String tableContext;

        public ProcessedAttachments(List<Media> images, List<String> imageNames, String tableContext) {
            this.images = images;
            this.imageNames = imageNames;
            this.tableContext = tableContext;
        }

        public static ProcessedAttachments empty() {
            return new ProcessedAttachments(List.of(), List.of(), "");
        }

        public boolean isEmpty() {
            return images.isEmpty() && !StringUtils.hasText(tableContext);
        }
    }
}
