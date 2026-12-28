package com.limapul.typinggame.config;

import java.nio.charset.StandardCharsets;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.limapul.typinggame.enums.UserRoleEnum;
import com.limapul.typinggame.service.LoginUserDetailsService;
import lombok.RequiredArgsConstructor;

/**
 * Spring Securityの認証・認可設定です。
 *
 * JWT Bearer認証、APIごとの認可ルール、認証・認可失敗時のレスポンスを設定します。
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** JWTのsubjectに設定したユーザーIDからログインユーザー情報を復元するサービスです。 */
    private final LoginUserDetailsService loginUserDetailsService;

    /** 同梱したVueアプリの画面や静的ファイルを公開するパスの設定です。 */
    private final BundledFrontendConfig bundledFrontend;

    /**
     * 公開API、ログインが必要なAPI、管理者向けAPIのアクセス条件を設定します。
     *
     * Vue同梱JARでは、公開パスへのGETとHEADも認証なしで許可します。
     *
     * @param http リクエストの認証・認可を設定するビルダー
     * @return JWT認証とURLごとのアクセス条件を適用するフィルターチェーン
     * @throws Exception フィルターチェーンを組み立てられない場合
     */
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        // 認証情報はリクエストごとのBearer tokenから復元し、HTTPセッションには保存しません。
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.csrf(csrf -> csrf.disable());
        http.cors(Customizer.withDefaults());
        http.formLogin(form -> form.disable());
        http.httpBasic(basic -> basic.disable());
        http.oauth2ResourceServer(oauth2 -> oauth2
                .authenticationEntryPoint(this::writeUnauthorizedResponse)
                .accessDeniedHandler(this::writeForbiddenResponse)
                .jwt(jwt -> jwt.jwtAuthenticationConverter(
                        new JwtLoginUserDetailsConverter(loginUserDetailsService))));
        http.exceptionHandling(exception -> exception
                .authenticationEntryPoint(this::writeUnauthorizedResponse)
                .accessDeniedHandler(this::writeForbiddenResponse));

        // 公開APIと認証必須APIを分け、/api/me/** などはJWT認証を要求します。
        // /api/admin/** は管理者だけが呼び出せます。管理用APIはこのパス配下に置きます。
        http.authorizeHttpRequests(auth -> {
            auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/users", "/api/auth/login").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/rankings/**").permitAll()
                    .requestMatchers("/api/admin/**").hasRole(UserRoleEnum.ADMIN.name())
                    .requestMatchers("/api/**").authenticated();
            if (!bundledFrontend.publicPaths().isEmpty()) {
                String[] frontendPaths = bundledFrontend.publicPaths().toArray(String[]::new);
                auth.requestMatchers(HttpMethod.GET, frontendPaths).permitAll()
                        .requestMatchers(HttpMethod.HEAD, frontendPaths).permitAll()
                        // 静的ファイルが見つからないときは、内部エラー処理を通して404を返します。
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
            }
            auth.anyRequest().authenticated();
        });

        return http.build();
    }

    /**
     * 認証失敗時のレスポンスを書き込みます。
     *
     * @param request HTTPリクエスト
     * @param response HTTPレスポンス
     * @param authException 認証例外
     * @throws java.io.IOException レスポンス書き込みに失敗した場合
     */
    private void writeUnauthorizedResponse(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws java.io.IOException {
        // FE側のエラー表示を共通化するため、JWT認証失敗もfieldErrors形式で返します。
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("""
                {"fieldErrors":[{"errorCode":"UNAUTHORIZED","field":"","message":"ログインしてください。"}]}
                """);
    }

    /**
     * 権限不足時のレスポンスを書き込みます。
     *
     * @param request HTTPリクエスト
     * @param response HTTPレスポンス
     * @param accessDeniedException 認可例外
     * @throws java.io.IOException レスポンス書き込みに失敗した場合
     */
    private void writeForbiddenResponse(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws java.io.IOException {
        // 401と同じfieldErrors形式にそろえ、FE側で権限不足を判別できるようにします。
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("""
                {"fieldErrors":[{"errorCode":"FORBIDDEN","field":"","message":"この操作を行う権限がありません。"}]}
                """);
    }

    /**
     * パスワード暗号化に利用するEncoderを生成します。
     *
     * @return BCryptのPasswordEncoder
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Controllerから認証処理を呼び出すためのAuthenticationManagerを取得します。
     *
     * @param configuration 認証設定
     * @return AuthenticationManager
     * @throws Exception 取得に失敗した場合
     */
    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }
}
