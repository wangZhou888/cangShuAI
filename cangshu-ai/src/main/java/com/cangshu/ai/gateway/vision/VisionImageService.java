package com.cangshu.ai.gateway.vision;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.common.constant.Constants;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.FileUploadUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.data.message.ImageContent;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 图片输入物化：把上传接口返回的本地图片地址（/profile/...）读成 base64 的 LangChain4j 图片内容。
 * <p>
 * 只认本系统上传目录里的文件，原因有二：模型厂商在自己的服务器上抓不到我们的内网/本机地址，
 * 把 URL 直接交给模型等于让它看一张打不开的图，必须由网关读盘转 base64；
 * 另外这也杜绝了「前端传任意外链、后端替它发请求」的 SSRF 面。
 * <p>
 * 读盘失败分两种口径：本轮提问严格报错（用户能立刻知道图没上传成功、可以重传），
 * 历史回放静默跳过（不能因为一张被清理的过期图片让整个会话再也问不动）。
 */
@Slf4j
@Component
public class VisionImageService {

    /**
     * 支持的图片扩展名 → 媒体类型。与全局上传白名单（MimeTypeUtils.DEFAULT_ALLOWED_EXTENSION）
     * 里的图片段保持一致：webp 不在白名单，上传阶段就会被拒，这里也就不认。
     */
    private static final Map<String, String> MIME_BY_EXTENSION = Map.of(
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "gif", "image/gif",
            "bmp", "image/bmp");

    @Resource
    private AiGatewayProperties gatewayProperties;

    /** 本轮提问携带的图片：任一地址非法/超限/读不到都直接报错给用户 */
    public List<ImageContent> readForTurn(List<String> imageUrls) {
        return read(imageUrls, true);
    }

    /** 历史消息里的图片：坏图跳过（只记日志），保证会话不会因为一条老图片彻底问不动 */
    public List<ImageContent> readForHistory(List<String> imageUrls) {
        return read(imageUrls, false);
    }

    private List<ImageContent> read(List<String> imageUrls, boolean strict) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return List.of();
        }
        AiGatewayProperties.Vision vision = gatewayProperties.getVision();
        int maxImages = Math.max(1, vision.getMaxImages());
        long maxSingle = (long) Math.max(1, vision.getMaxImageMb()) * 1024 * 1024;
        long maxTotal = (long) Math.max(1, vision.getMaxTotalMb()) * 1024 * 1024;

        List<ImageContent> contents = new ArrayList<>(imageUrls.size());
        long usedBytes = 0;
        for (String url : imageUrls) {
            if (contents.size() >= maxImages) {
                if (strict) {
                    throw new ServiceException("单次最多携带 " + maxImages + " 张图片，请减少后重试");
                }
                break;
            }
            try {
                Payload payload = loadOne(url, maxSingle, maxTotal - usedBytes);
                contents.add(payload.content());
                usedBytes += payload.bytes();
            } catch (ServiceException e) {
                if (strict) {
                    throw e;
                }
                log.warn("[AI网关] 历史图片已跳过 url={}, reason={}", url, e.getMessage());
            } catch (IOException e) {
                if (strict) {
                    throw new ServiceException("图片读取失败，请重新上传后再试");
                }
                log.warn("[AI网关] 历史图片读取失败已跳过 url={}, error={}", url, e.getMessage());
            }
        }
        return contents;
    }

    /** 单张图片的读取结果：内容 + 原始字节数（供总量口径累计） */
    private record Payload(ImageContent content, long bytes) {
    }

    private Payload loadOne(String url, long maxSingle, long remainTotal) throws IOException {
        if (StringUtils.isBlank(url)) {
            throw new ServiceException("图片地址不能为空");
        }
        LocalImage image = toLocal(url);
        String extension = extensionOf(image.relativePath());
        String mimeType = MIME_BY_EXTENSION.get(extension);
        if (mimeType == null) {
            throw new ServiceException("图片格式不支持：【" + extension + "】，可选 png/jpg/jpeg/gif/bmp");
        }
        long bytes = image.file().length();
        if (bytes <= 0) {
            throw new ServiceException("图片文件为空，请重新上传");
        }
        if (bytes > maxSingle) {
            throw new ServiceException("单张图片不能超过 " + maxSingle / 1024 / 1024 + "MB，请压缩后再上传");
        }
        if (bytes > remainTotal) {
            throw new ServiceException("本次图片总量已超出上限，请减少张数或压缩后再试");
        }
        byte[] raw = Files.readAllBytes(image.file().toPath());
        return new Payload(ImageContent.from(Base64.getEncoder().encodeToString(raw), mimeType), bytes);
    }

    /** 上传地址 → 上传目录下的真实文件（越界即拒） */
    private LocalImage toLocal(String url) {
        String path = url.trim();
        if (path.startsWith("http://") || path.startsWith("https://")) {
            int hostEnd = path.indexOf('/', path.indexOf("//") + 2);
            path = hostEnd < 0 ? "" : path.substring(hostEnd);
        }
        int query = path.indexOf('?');
        if (query >= 0) {
            path = path.substring(0, query);
        }
        String prefix = Constants.RESOURCE_PREFIX + "/";
        if (!path.startsWith(prefix)) {
            throw new ServiceException("图片地址不是本系统上传的文件：" + StringUtils.substring(url, 0, 120));
        }
        String relative = path.substring(prefix.length());
        try {
            File root = new File(FileUploadUtils.getProfile()).getCanonicalFile();
            File target = new File(root, relative).getCanonicalFile();
            // 比对带上分隔符，否则 uploadPathEvil 这种同层目录名能蹭过 startsWith 校验
            if (!target.getPath().startsWith(root.getPath() + File.separator)) {
                throw new ServiceException("图片地址越出上传目录，已拒绝");
            }
            if (!target.isFile()) {
                throw new ServiceException("图片文件不存在或已被清理，请重新上传");
            }
            return new LocalImage(target, relative);
        } catch (IOException e) {
            throw new ServiceException("图片路径非法");
        }
    }

    /** 本地文件 + 上传目录内的相对路径（相对路径用于取扩展名） */
    private record LocalImage(File file, String relativePath) {
    }

    private String extensionOf(String relativePath) {
        int dot = relativePath.lastIndexOf('.');
        return dot < 0 ? "" : relativePath.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
