package com.mysteel.ai.gateway.model;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

public class APIKey implements Authentication {
    
    private static final long serialVersionUID = 1L;

    /**
     * 用于 API 请求认证的敏感凭证，必须保密
     * 形如sk-xxxxx
     */
    @Getter
    @Setter
    @JsonIgnore
    private String secretKey;
    
    /**
     * API Key ID 是密钥的管理标识符
     */
    @Getter
    @Setter
    @JsonIgnore
    private String id;

	/**
	 * app account
	 */
    @Setter
	private String name;
	
	/**
	 * app account描述
	 */
    @Setter
    @JsonIgnore
	private String description;
	
	/**
	 * 约束
	 */
    @Setter
	private Restriction restriction;
	
	public Restriction getRestriction() {
	    return this.restriction;	
	}
	
	@Data
	public static class Restriction {
		
		/**
		 * 允许调用的模型
		 */
		private List<String> models;
		
		/**
		 * token配额
		 * @deprecated
		 */
		private Long quota;
		
		/**
         * 并发访问限制 
         */
        private Integer concurrent;
        
//        /**
//         * 允许访问的MCP server
//         */
//        private List<String> mcpServers;
		
	}

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return null;
    }

    @Override
    @JsonIgnore
    public Object getCredentials() {
        return null;
    }

    @Override
    @JsonIgnore
    public Object getDetails() {
        return null;
    }

    @Override
    @JsonIgnore
    public Object getPrincipal() {
        return name;
    }

    @Override
    @JsonIgnore
    public boolean isAuthenticated() {
        return false;
    }

    @Override
    @JsonIgnore
    public void setAuthenticated(boolean isAuthenticated) throws IllegalArgumentException {
    }

    @Override
    public String getName() {
        return name;
    }
}
