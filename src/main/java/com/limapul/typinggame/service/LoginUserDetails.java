package com.limapul.typinggame.service;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.limapul.typinggame.enums.UserRoleEnum;
import lombok.Getter;
import lombok.Setter;

/**
 * Spring Securityの認証処理で利用するログインユーザー情報です。
 */
@Getter
@Setter
public class LoginUserDetails implements UserDetails {

    /** シリアルバージョンUIDです。 */
    private static final long serialVersionUID = 1L;

    /** ユーザーIDです。 */
    private Long userId;

    /** ログインメールアドレスです。 */
    private String username;

    /** 暗号化済みパスワードです。 */
    private String password;

    /** 発行済みJWTの有効性を判定するトークン世代です。 */
    private long tokenVersion;

    /** ユーザー権限です。 */
    private UserRoleEnum role;

    /**
     * ユーザーに付与されている権限を返します。
     *
     * <p>
     * JWT認証ではリクエストごとにDBからユーザーを読み直すため、
     * 権限を変更した場合も再ログインを待たずに次のリクエストから反映されます。
     * </p>
     *
     * @return 権限一覧
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (role == null) {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority(role.getAuthority()));
    }

    /**
     * アカウントが有効期限内かを返します。
     *
     * @return 有効期限内の場合はtrue
     */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * アカウントがロックされていないかを返します。
     *
     * @return ロックされていない場合はtrue
     */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /**
     * 資格情報が有効期限内かを返します。
     *
     * @return 有効期限内の場合はtrue
     */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * アカウントが有効かを返します。
     *
     * @return 有効な場合はtrue
     */
    @Override
    public boolean isEnabled() {
        return true;
    }
}
