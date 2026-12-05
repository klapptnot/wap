package ari.wap

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class Route(val title: String, val navLabel: String, val tab: Boolean,) {
  Home("WAP", "Home", true),
  Features("Features", "Features", true),
  AutoSend("Auto-send", "Auto-send", true),
  Settings("Settings", "Settings", true),
  Status("Status", "Status", false),
  Permissions("API permissions", "Permissions", false),
  ApiReference("API reference", "API", false),
  About("About", "About", false),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WapApp(controller: WapController) {
  var route by rememberSaveable { mutableStateOf(Route.Home.name) }
  var backRoute by rememberSaveable { mutableStateOf(Route.Home.name) }
  val current = Route.entries.firstOrNull { it.name == route } ?: Route.Home
  val snackbar = remember { SnackbarHostState() }

  LaunchedEffect(controller.message) {
    val msg = controller.message ?: return@LaunchedEffect
    snackbar.showSnackbar(msg.text)
    controller.message = null
  }

  WapTheme(controller.themeMode, controller.dynamicColors) {
    Surface(
      modifier = Modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.background,
    ) {
      Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
          TopAppBar(
            title = {
              Text(
                current.title,
                style = MaterialTheme.typography.titleLargeEmphasized,
              )
            },
            navigationIcon = {
              if (!current.tab) {
                IconButton(onClick = { route = backRoute }) {
                  AppIcon(
                    icon = { ctx, tint ->
                      AppIcons.chevronLeft(ctx, tint)
                    },
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(Dimens.IconSize),
                  )
                }
              }
            },
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
              ),
          )
        },
        snackbarHost = {
          SnackbarHost(
            snackbar,
            modifier =
              Modifier
                .navigationBarsPadding()
                .padding(bottom = Dimens.NavBarContentInset),
          )
        },
      ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
          when (current) {
            Route.Home -> {
              HomeScreen(controller) {
                backRoute = Route.Home.name
                route = it.name
              }
            }

            Route.Features -> {
              FeaturesScreen(controller)
            }

            Route.AutoSend -> {
              AutoSendScreen(controller) {
                backRoute = Route.AutoSend.name
                route = Route.ApiReference.name
              }
            }

            Route.Settings -> {
              SettingsScreen(controller) {
                backRoute = Route.Settings.name
                route = Route.About.name
              }
            }

            Route.Status -> {
              StatusScreen(controller)
            }

            Route.Permissions -> {
              PermissionsScreen(controller)
            }

            Route.ApiReference -> {
              ApiReferenceScreen()
            }

            Route.About -> {
              AboutScreen()
            }
          }
          WapBottomBar(
            current = current,
            onSelect = { route = it.name },
            modifier = Modifier.align(Alignment.BottomCenter),
          )
        }
      }
    }
  }
}

@Composable
private fun WapBottomBar(
  current: Route,
  onSelect: (Route) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(
          horizontal = Dimens.NavBarHorizontalPadding,
          vertical = Dimens.NavBarVerticalPadding,
        ),
  ) {
    Surface(
      shape = RoundedCornerShape(Dimens.NavBarRadius),
      color = MaterialTheme.colorScheme.surfaceContainer,
      tonalElevation = Dimens.NavBarTonalElevation,
      shadowElevation = Dimens.NavBarShadowElevation,
    ) {
      NavigationBar(
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Route.entries.filter { it.tab }.forEach { route ->
          NavigationBarItem(
            selected = current == route,
            onClick = { onSelect(route) },
            icon = {
              AppIcon(
                icon = { ctx, tint -> navIcon(route, ctx, tint) },
                tint = LocalContentColor.current,
                modifier = Modifier.size(Dimens.IconSize),
              )
            },
            label = { Text(route.navLabel) },
          )
        }
      }
    }
  }
}

private fun navIcon(route: Route, ctx: Context, tint: Int): Drawable =
  when (route) {
    Route.Home -> AppIcons.home(ctx, tint)
    Route.Features -> AppIcons.features(ctx, tint)
    Route.AutoSend -> AppIcons.share(ctx, tint)
    Route.Settings -> AppIcons.gear(ctx, tint)
    else -> AppIcons.home(ctx, tint)
  }
