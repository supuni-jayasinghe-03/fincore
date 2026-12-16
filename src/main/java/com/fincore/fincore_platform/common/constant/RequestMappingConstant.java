package com.fincore.fincore_platform.common.constant;

public class RequestMappingConstant {

    private RequestMappingConstant() {}

    public static final String API = "/api";
    public static final String V1 = "/v1";
    public static final String API_V1 = API + V1;
    public static final String CUSTOMERS_API = API_V1 + "/customers";
    public static final String ACCOUNTS_API = API_V1 + "/accounts";
    public static final String WALLET_API = API_V1 + "/wallets";
    public static final String PAYMENT_API = API_V1 + "/payments";
    public static final String RECONCILIATION_API = API_V1 + "/reconciliation";
    public static final String AUTH_API = API_V1 + "/auth";
    public static final String WEBHOOK_API = API_V1 + "webhooks";

}
