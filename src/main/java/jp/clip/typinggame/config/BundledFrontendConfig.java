package jp.clip.typinggame.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Vueビルドが同梱されたときだけ、生成済みの画面URLと静的ファイルを公開します。 */
@Configuration
class BundledFrontendConfig implements WebMvcConfigurer {

    private static final Pattern PAGE_PATH = Pattern.compile("[a-zA-Z0-9][a-zA-Z0-9_-]*(/[a-zA-Z0-9][a-zA-Z0-9_-]*)?");
    private static final Set<String> RESERVED_ROOTS = Set.of(
            "api", "error", "v3", "swagger-ui", "assets", "images", "videos", "blog_store");
    private static final List<String> STATIC_PATHS = List.of(
            "/", "/index.html", "/favicon.ico", "/assets/**", "/images/**", "/videos/**", "/blog_store/**");

    private final List<String> pagePaths;
    private final List<String> publicPaths;

    /** ビルドが生成したルート一覧を読み、MVCと認可が同じ画面URLを使えるようにします。 */
    BundledFrontendConfig() throws IOException {
        ClassPathResource routeManifest = new ClassPathResource("static/frontend-routes.txt");
        if (!routeManifest.exists()) {
            pagePaths = List.of();
            publicPaths = List.of();
            return;
        }

        List<String> registeredPages = new ArrayList<>();
        for (String route : routeManifest.getContentAsString(StandardCharsets.UTF_8).lines().toList()) {
            String rootSegment = route.split("/", 2)[0];
            if (!PAGE_PATH.matcher(route).matches() || RESERVED_ROOTS.contains(rootSegment)) {
                throw new IllegalStateException("Invalid frontend route: " + route);
            }
            registeredPages.add("/" + route);
            registeredPages.add("/" + route + "/");
        }
        pagePaths = List.copyOf(registeredPages);
        List<String> permittedPaths = new ArrayList<>(STATIC_PATHS);
        permittedPaths.addAll(pagePaths);
        publicPaths = List.copyOf(permittedPaths);
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String pagePath : pagePaths) {
            registry.addViewController(pagePath).setViewName("forward:/index.html");
        }
    }

    /** 公開する読み取り用パス。API専用JARでは空です。 */
    List<String> publicPaths() {
        return publicPaths;
    }
}
