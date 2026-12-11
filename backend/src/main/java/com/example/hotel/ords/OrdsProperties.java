package com.example.hotel.ords;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Kết nối tới REST API ORDS định nghĩa trong database/05_ords_api.sql.
 *
 * @param baseUrl      URL ORDS của schema, ví dụ https://oracleapex.com/ords/my_workspace
 * @param clientId     client OAuth2 (bỏ trống nếu module không bật privilege)
 * @param clientSecret secret của client OAuth2
 */
@ConfigurationProperties("ords")
public record OrdsProperties(String baseUrl, String clientId, String clientSecret) {

	public OrdsProperties {
		if (baseUrl == null || baseUrl.isBlank()) {
			throw new IllegalStateException("Thiếu ORDS_BASE_URL (ví dụ https://oracleapex.com/ords/<schema-alias>)");
		}
		baseUrl = baseUrl.strip().replaceAll("/+$", "");
	}

	public boolean authEnabled() {
		return clientId != null && !clientId.isBlank();
	}

	String moduleUrl() {
		return baseUrl + "/hotel";
	}

	String tokenUrl() {
		return baseUrl + "/oauth/token";
	}

}
