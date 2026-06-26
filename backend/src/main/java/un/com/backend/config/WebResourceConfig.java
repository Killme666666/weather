package un.com.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;
import java.nio.file.Paths;

/**
 * 静态资源配置 - 头像上传目录映射
 */
@Configuration
public class WebResourceConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 获取绝对路径，确保 file: 协议能正确解析
        File dir = new File(uploadDir);
        if (!dir.isAbsolute()) {
            // 相对路径转绝对路径（相对于项目运行目录）
            dir = Paths.get(System.getProperty("user.dir"), uploadDir).toFile();
        }
        if (!dir.exists())
            dir.mkdirs();

        String absolutePath = dir.getAbsolutePath().replace("\\", "/");
        // 确保路径以 / 结尾
        if (!absolutePath.endsWith("/")) {
            absolutePath += "/";
        }

        // 映射 /uploads/** 到文件系统的 uploads 目录
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + absolutePath);

        // 也映射 /api/uploads/** 以防前端使用 /api 前缀
        registry.addResourceHandler("/api/uploads/**")
                .addResourceLocations("file:" + absolutePath);
    }
}
