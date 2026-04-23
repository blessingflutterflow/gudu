package com.lokaleza.gudustokvel.navigation

sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding")
    data object PhoneAuth : Screen("phone_auth")
    data object OtpVerification : Screen("otp_verification")
    data object ProfileSetup : Screen("profile_setup")
    data object EmptyState : Screen("empty_state")
    data object JoinStokvel : Screen("join_stokvel")
    data object CreateStokvel : Screen("create_stokvel")
    data object Dashboard : Screen("dashboard")
    data object ProfileManagement : Screen("profile_management")
    data object AddProfile : Screen("add_profile")
    data object Contribution : Screen("contribution")
    data object LoanDashboard : Screen("loan_dashboard")
    data object LoanRequest : Screen("loan_request")
    data object LoanAdmin : Screen("loan_admin")
    data object BankDetails : Screen("bank_details")
    // New screens
    data object MemberApproval : Screen("member_approval")
    data object Earnings : Screen("earnings")
    data object ManageMembers : Screen("manage_members")
    data object MemberEarnings : Screen("member_earnings/{profileId}/{profileName}/{totalEarned}") {
        fun createRoute(profileId: String, profileName: String, totalEarned: Double): String {
            return "member_earnings/$profileId/${java.net.URLEncoder.encode(profileName, "UTF-8")}/$totalEarned"
        }
    }
}
