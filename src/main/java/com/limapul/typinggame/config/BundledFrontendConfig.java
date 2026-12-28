package com.limapul.typinggame.config;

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

/**
 * JARに同梱したVueアプリの画面URLを登録する設定です。
 *
 * 画面URLを直接開けるように、ビルド時に生成したルート一覧を読み込みます。
 * Spring Securityは、この設定から認証なしで取得できる画面と静的ファイルのパスを参照します。
 */
@Configuration
class BundledFrontendConfig implements WebMvcConfigurer {

    private static final Pattern PAGE_PATH = Pattern.compile("[a-zA-Z0-9][a-zA-Z0-9_-]*(/[a-zA-Z0-9][a-zA-Z0-9_-]*)?");

    /** APIや静的ファイルのURLと衝突しないよう、Vueの画面URLには使えない先頭部分です。 */
    private static final Set<String> RESERVED_ROOTS = Set.of(
            "api", "error", "v3", "swagger-ui", "assets", "images", "videos", "blog_store");
    private static final List<String> STATIC_PATHS = List.of(
            "/", "/index.html", "/favicon.ico", "/assets/**", "/images/**", "/videos/**", "/blog_store/**");

    private final List<String> pagePaths;
    private final List<String> publicPaths;

    /**
     * 同梱したルート一覧から、末尾のスラッシュの有無に対応する画面URLを組み立てます。
     *
     * ルート一覧を持たないAPI専用JARでは、画面URLと公開パスを空にします。
     *
     * @throws IOException 同梱したルート一覧を読み込めない場合
     * @throws IllegalStateException 画面URLに使えない形式や予約済みの先頭部分が含まれる場合
     */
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

    /**
     * 登録済みの画面URLを直接開いたときに、Spring MVCからVueの {@code /index.html} へ内部転送します。
     *
     * ブラウザのURLを保つため、Vue RouterがそのURLに対応する画面を表示できます。
     *
     * @param registry Spring MVCの画面URLを登録するためのレジストリ
     */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String pagePath : pagePaths) {
            registry.addViewController(pagePath).setViewName("forward:/index.html");
        }
    }

    /**
     * 認証なしでGETまたはHEADリクエストを受け付ける画面と静的ファイルのパスを返します。
     *
     * @return 公開パスの変更できない一覧。API専用JARでは空の一覧
     */
    List<String> publicPaths() {
        return publicPaths;
    }
}
