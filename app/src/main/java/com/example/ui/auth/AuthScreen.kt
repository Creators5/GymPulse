package com.example.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AUTHORIZED_OWNER_EMAIL
import com.example.data.model.AuthMode
import com.example.data.model.AuthPortal
import com.example.ui.AuthFormState
import com.example.ui.components.AthleticImageBanner
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonLimeContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AuthScreen(
    authFormState: AuthFormState,
    onLogin: (AuthPortal, String, String) -> Unit,
    onSignUpOwner: (String, String, String) -> Unit,
    onSignUpMember: (String, String, String, String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPortal by rememberSaveable { mutableStateOf(AuthPortal.MEMBER) }
    var memberMode by rememberSaveable { mutableStateOf(AuthMode.LOGIN) }
    var ownerMode by rememberSaveable {
        mutableStateOf(if (authFormState.ownerAccountExists) AuthMode.LOGIN else AuthMode.SIGN_UP)
    }

    LaunchedEffect(authFormState.ownerAccountExists) {
        if (!authFormState.ownerAccountExists && ownerMode == AuthMode.LOGIN) {
            ownerMode = AuthMode.SIGN_UP
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "auth_brand_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(NeonLime, Color(0xFF9BFF00))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = "GymPulse logo",
                                tint = OnNeonLime,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "GymPulse",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "IronForge Fitness Club • Indiranagar",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item(key = "auth_banner") {
                val isOwner = selectedPortal == AuthPortal.OWNER
                AthleticImageBanner(
                    drawableRes = R.drawable.img_gym_hero,
                    contentDescription = "GymPulse training floor",
                    badgeText = if (isOwner) "OWNER & TRAINER ACCESS" else "MEMBER COMPANION",
                    title = if (isOwner) "Gym Console Login" else "Athlete Sign In & Join",
                    subtitle = if (isOwner) {
                        "Authorized owner email unlocks both Owner & Member views"
                    } else {
                        "Track live crowd, workouts, and Indian diet plans"
                    }
                )
            }

            item(key = "portal_selector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PortalCardButton(
                        title = "Gym Member",
                        subtitle = "Members only view",
                        icon = Icons.Rounded.Person,
                        accent = ElectricCyan,
                        selected = selectedPortal == AuthPortal.MEMBER,
                        onClick = {
                            selectedPortal = AuthPortal.MEMBER
                            onClearError()
                        },
                        testTag = "auth_portal_member",
                        modifier = Modifier.weight(1f)
                    )
                    PortalCardButton(
                        title = "Gym Owner",
                        subtitle = "Owner + Member",
                        icon = Icons.Rounded.AdminPanelSettings,
                        accent = NeonLime,
                        selected = selectedPortal == AuthPortal.OWNER,
                        onClick = {
                            selectedPortal = AuthPortal.OWNER
                            onClearError()
                        },
                        testTag = "auth_portal_owner",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "auth_portal_form") {
                AnimatedContent(
                    targetState = selectedPortal,
                    label = "authPortalTransition"
                ) { portal ->
                    when (portal) {
                        AuthPortal.MEMBER -> MemberAuthCard(
                            mode = memberMode,
                            onModeChange = {
                                memberMode = it
                                onClearError()
                            },
                            isLoading = authFormState.isLoading,
                            serverError = authFormState.errorMessage,
                            onLogin = { email, password ->
                                onLogin(AuthPortal.MEMBER, email, password)
                            },
                            onSignUp = onSignUpMember
                        )

                        AuthPortal.OWNER -> OwnerAuthCard(
                            mode = ownerMode,
                            ownerExists = authFormState.ownerAccountExists,
                            onModeChange = {
                                ownerMode = it
                                onClearError()
                            },
                            isLoading = authFormState.isLoading,
                            serverError = authFormState.errorMessage,
                            onLogin = { email, password ->
                                onLogin(AuthPortal.OWNER, email, password)
                            },
                            onSignUpOwner = onSignUpOwner
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun PortalCardButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.14f) else SlateCard,
        label = "portalCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else SlateBorder,
        label = "portalCardBorder"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) TextPrimary else TextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accent else TextMuted
                )
            }
        }
    }
}

@Composable
private fun MemberAuthCard(
    mode: AuthMode,
    onModeChange: (AuthMode) -> Unit,
    isLoading: Boolean,
    serverError: String?,
    onLogin: (String, String) -> Unit,
    onSignUp: (String, String, String, String) -> Unit
) {
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayError = localError ?: serverError

    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AuthModeSegmentedSwitch(
                mode = mode,
                accentColor = ElectricCyan,
                onModeSelected = {
                    localError = null
                    onModeChange(it)
                },
                loginTag = "member_mode_login",
                signUpTag = "member_mode_signup"
            )

            if (mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        localError = null
                    },
                    label = { Text("Full Name") },
                    placeholder = { Text("e.g., Rohit Sharma", color = TextMuted) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = ElectricCyan)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = authTextFieldColors(ElectricCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_signup_name")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { input ->
                        phone = input.filter { it.isDigit() }.take(10)
                        localError = null
                    },
                    label = { Text("Mobile Number (+91)") },
                    placeholder = { Text("9876543210", color = TextMuted) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Phone, contentDescription = null, tint = ElectricCyan)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = authTextFieldColors(ElectricCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_signup_phone")
                )

                Surface(
                    color = SlateElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Membership plans, start/expiry dates, and gym access are assigned exclusively by the Gym Owner after you join.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    localError = null
                },
                label = { Text("Member Email") },
                placeholder = { Text("you@gmail.com", color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Email, contentDescription = null, tint = ElectricCyan)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = authTextFieldColors(ElectricCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (mode == AuthMode.LOGIN) "member_login_email" else "member_signup_email")
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    localError = null
                },
                label = { Text("Password") },
                placeholder = { Text("Minimum 6 characters", color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = ElectricCyan)
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password visibility",
                            tint = TextSecondary
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = authTextFieldColors(ElectricCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (mode == AuthMode.LOGIN) "member_login_password" else "member_signup_password")
            )

            if (mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        localError = null
                    },
                    label = { Text("Confirm Password") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = ElectricCyan)
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = authTextFieldColors(ElectricCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_signup_confirm_password")
                )
            }

            if (displayError != null) {
                AuthErrorBanner(message = displayError)
            }

            Button(
                onClick = {
                    if (mode == AuthMode.LOGIN) {
                        onLogin(email, password)
                    } else {
                        if (password != confirmPassword) {
                            localError = "Passwords do not match."
                        } else {
                            onSignUp(fullName, phone, email, password)
                        }
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = OnNeonLime
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(if (mode == AuthMode.LOGIN) "member_login_submit" else "member_signup_submit")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = OnNeonLime,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (mode == AuthMode.LOGIN) "Login as Gym Member" else "Create Member Account",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Standard member emails open the Member Companion interface only.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun OwnerAuthCard(
    mode: AuthMode,
    ownerExists: Boolean,
    onModeChange: (AuthMode) -> Unit,
    isLoading: Boolean,
    serverError: String?,
    onLogin: (String, String) -> Unit,
    onSignUpOwner: (String, String, String) -> Unit
) {
    var fullName by rememberSaveable { mutableStateOf("Vikramaditya Mehta") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayError = localError ?: serverError

    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.5.dp, NeonLime.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = NeonLimeContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Authorized Owner Access",
                            tint = NeonLime,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Authorized Owner Email",
                            style = MaterialTheme.typography.titleSmall,
                            color = NeonLime
                        )
                    }
                    Text(
                        text = "$AUTHORIZED_OWNER_EMAIL unlocks both Owner Console and Member Companion views.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    AssistChip(
                        onClick = {
                            email = AUTHORIZED_OWNER_EMAIL
                            localError = null
                        },
                        label = {
                            Text(
                                text = "Use $AUTHORIZED_OWNER_EMAIL",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = SlateElevated,
                            labelColor = NeonLime
                        ),
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fill_owner_email_chip")
                    )
                }
            }

            AuthModeSegmentedSwitch(
                mode = mode,
                accentColor = NeonLime,
                onModeSelected = {
                    localError = null
                    onModeChange(it)
                },
                loginTag = "owner_mode_login",
                signUpTag = "owner_mode_signup",
                signUpLabel = if (ownerExists) "Sign Up" else "Setup Owner"
            )

            if (mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        localError = null
                    },
                    label = { Text("Owner / Head Coach Name") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = NeonLime)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = authTextFieldColors(NeonLime),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_signup_name")
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    localError = null
                },
                label = { Text("Owner Email") },
                placeholder = { Text(AUTHORIZED_OWNER_EMAIL, color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Email, contentDescription = null, tint = NeonLime)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = authTextFieldColors(NeonLime),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (mode == AuthMode.LOGIN) "owner_login_email" else "owner_signup_email")
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    localError = null
                },
                label = { Text(if (mode == AuthMode.SIGN_UP) "Create Owner Password" else "Owner Password") },
                placeholder = { Text("Minimum 6 characters", color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = NeonLime)
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password visibility",
                            tint = TextSecondary
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = authTextFieldColors(NeonLime),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (mode == AuthMode.LOGIN) "owner_login_password" else "owner_signup_password")
            )

            if (mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        localError = null
                    },
                    label = { Text("Confirm Password") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = NeonLime)
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = authTextFieldColors(NeonLime),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_signup_confirm_password")
                )
            }

            if (displayError != null) {
                AuthErrorBanner(message = displayError)
            }

            Button(
                onClick = {
                    if (mode == AuthMode.LOGIN) {
                        onLogin(email, password)
                    } else {
                        if (password != confirmPassword) {
                            localError = "Passwords do not match."
                        } else {
                            onSignUpOwner(fullName, email, password)
                        }
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonLime,
                    contentColor = OnNeonLime
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(if (mode == AuthMode.LOGIN) "owner_login_submit" else "owner_signup_submit")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = OnNeonLime,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (mode == AuthMode.LOGIN) {
                        "Unlock Owner & Member Views"
                    } else {
                        "Activate Owner Account"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (ownerExists && mode == AuthMode.SIGN_UP) {
                Text(
                    text = "Owner account is already activated. Switch to Login to sign in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusEmerald
                )
            }
        }
    }
}

@Composable
private fun AuthModeSegmentedSwitch(
    mode: AuthMode,
    accentColor: Color,
    onModeSelected: (AuthMode) -> Unit,
    loginTag: String,
    signUpTag: String,
    loginLabel: String = "Login",
    signUpLabel: String = "Sign Up"
) {
    Surface(
        color = SlateElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Triple(AuthMode.LOGIN, loginLabel, loginTag),
                Triple(AuthMode.SIGN_UP, signUpLabel, signUpTag)
            ).forEach { (itemMode, label, tag) ->
                val selected = mode == itemMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) accentColor else Color.Transparent)
                        .clickable { onModeSelected(itemMode) }
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) OnNeonLime else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Surface(
        color = StatusCrimsonBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error",
                tint = StatusCrimson,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun authTextFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SlateElevated,
    unfocusedContainerColor = SlateElevated,
    focusedBorderColor = accent,
    unfocusedBorderColor = SlateBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = accent,
    unfocusedLabelColor = TextSecondary,
    cursorColor = accent
)
