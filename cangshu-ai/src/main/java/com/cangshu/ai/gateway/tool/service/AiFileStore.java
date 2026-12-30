package com.cangshu.ai.gateway.tool.service;

import com.cangshu.common.constant.Constants;
import com.cangshu.common.utils.IdUtils;
import com.cangshu.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * agent 工具产物的统一落盘：上传目录（{@code cangshu.profile}）下的 ai-files/日期/短UUID-文件名，
 * 走 {@code /profile/**} 已有的静态映射，所以返回的地址天然可下载，不需要额外接口。
 * <p>
 * 文本、Office、PDF 工具共用这一份，是因为「文件名清洗 + 不越出上传根目录 + 不覆盖历史产物」
 * 属于安全边界，几处各写一遍迟早会漂移。扩展名白名单留给各工具自己定（纯文本 / docx、xlsx / pdf 口径不同）。
 */
@Component
public class AiFileStore {

    /** 与人工上传的图片、模型生成的图片分目录存放 */
    private static final String SUB_DIR = "ai-files";
    /** 文件名主体上限，避免超长名把下载链接和列表撑爆 */
    private static final int MAX_BASE_NAME_CHARS = 60;
    /** 保留中文、字母数字下划线、点、短横和空格，其余（路径分隔符、控制字符、emoji 等）直接丢掉 */
    private static final Pattern UNSAFE_CHAR = Pattern.compile("[^\\p{IsHan}\\w.\\- ]");
    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final Path profileRoot;

    public AiFileStore(@Value("${cangshu.profile:./uploadPath}") String profile) {
        this.profileRoot = Path.of(profile);
    }

    /**
     * 落盘结果。
     *
     * @param fileName  清洗后的文件名（含扩展名）
     * @param filePath  可直接交给前端的 /profile/... 地址
     * @param sizeBytes 真实写入字节数
     */
    public record Stored(String fileName, String filePath, long sizeBytes) {
    }

    /**
     * 写入一份产物。文件名先清洗再拼短 UUID，CREATE_NEW 保证同名不覆盖；
     * 目录层级完全由本方法生成，模型给的名字再怎么离谱也出不了上传根目录。
     */
    public Stored save(String requestedName, String extension, byte[] bytes) throws IOException {
        String fileName = sanitizeBaseName(requestedName) + "." + extension;
        String relative = SUB_DIR + "/" + LocalDate.now().format(DATE_PATH) + "/"
                + IdUtils.simpleUUID() + "-" + fileName;
        Path target = profileRoot.resolve(relative);
        Files.createDirectories(target.getParent());
        Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return new Stored(fileName, Constants.RESOURCE_PREFIX + "/" + relative, bytes.length);
    }

    /** 按落盘返回的 /profile 地址删除产物；只认本组件 ai-files 子目录内的路径，越界/非法路径返回 false */
    public boolean delete(String filePath) {
        String prefix = Constants.RESOURCE_PREFIX + "/" + SUB_DIR + "/";
        if (StringUtils.isBlank(filePath) || !filePath.startsWith(prefix)) {
            return false;
        }
        Path target = profileRoot.resolve(filePath.substring(Constants.RESOURCE_PREFIX.length() + 1)).normalize();
        if (!target.startsWith(profileRoot.normalize())) {
            return false;
        }
        try {
            return Files.deleteIfExists(target);
        } catch (IOException e) {
            return false;
        }
    }

    /** 清洗后的文件名主体（不含扩展名）：取末段、丢非法字符、空格与点串折成短横、截断、空则退化为 ai-file */
    public static String sanitizeBaseName(String requestedName) {
        String name = lastSegment(requestedName);
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        base = UNSAFE_CHAR.matcher(base).replaceAll("");
        base = base.replaceAll("[ .]+", "-").replaceAll("-{2,}", "-").replaceAll("^-+", "");
        base = StringUtils.substring(base, 0, MAX_BASE_NAME_CHARS).replaceAll("[-.]+$", "");
        return StringUtils.isBlank(base) ? "ai-file" : base;
    }

    /** 模型可能给出带目录甚至带盘符的地址，只认最后一段（各工具判扩展名也用它） */
    public static String lastSegment(String requestedName) {
        if (StringUtils.isBlank(requestedName)) {
            return "";
        }
        String name = requestedName.trim().replace('\\', '/');
        int slash = name.lastIndexOf('/');
        return slash < 0 ? name : name.substring(slash + 1);
    }

    /** 文件名末段的小写扩展名，没有扩展名（或以点结尾）返回空串；白名单由各工具自己判 */
    public static String extension(String requestedName) {
        String name = lastSegment(requestedName);
        int dot = name.lastIndexOf('.');
        return dot < 0 || dot == name.length() - 1 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
