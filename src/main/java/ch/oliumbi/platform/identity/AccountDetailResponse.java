package ch.oliumbi.platform.identity;

import java.util.List;

public record AccountDetailResponse(
        AccountResponse account,
        List<PermissionResponse> permissions) {

    public static AccountDetailResponse fromAccount(AccountEntity account, List<String> permissionNames) {
        return new AccountDetailResponse(
                AccountResponse.fromAccount(account),
                permissionNames.stream().map(PermissionResponse::new).toList());
    }
}
