package net.eggc.ryoikumemo

import net.eggc.ryoikumemo.ui.RyoikumemoNavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.activity.viewModels
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.initializer
import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Book
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import net.eggc.ryoikumemo.ui.AppDestinations
import net.eggc.ryoikumemo.ui.MainViewModel
import net.eggc.ryoikumemo.ui.components.isShortScreen
import net.eggc.ryoikumemo.ui.theme.RyoikumemoTheme


class MainActivity : ComponentActivity() {
    private val container by lazy { (application as RyoikuMemoApplication).container }

    // 画面の回転などで Activity が作り直されても、状態を引き継ぐ
    private val viewModel: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(container.authRepository, container.noteSession) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RyoikumemoTheme {
                RyoikumemoApp(viewModel, container)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RyoikumemoApp(viewModel: MainViewModel, container: AppContainer) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val currentDestination = AppDestinations.entries.find { it.route == currentRoute } ?: AppDestinations.TIMELINE
    val currentUser by viewModel.currentUser.collectAsState()
    val currentNote by viewModel.currentNote.collectAsState()

    val isConfirmingDiscard by viewModel.isConfirmingDiscard.collectAsState()

    if (isConfirmingDiscard) {
        AlertDialog(
            onDismissRequest = { viewModel.keepEditing() },
            title = { Text("変更を破棄") },
            text = { Text("保存していない変更があります。破棄して移動しますか？") },
            confirmButton = {
                TextButton(onClick = { viewModel.discardChanges() }) {
                    Text("破棄する")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.keepEditing() }) {
                    Text("編集を続ける")
                }
            }
        )
    }

    // 横向きの端末は高さが足りないので、上のバーを無くしてナビゲーションを左端に置く
    val isShort = isShortScreen()

    NavigationSuiteScaffold(
        layoutType = if (isShort) {
            NavigationSuiteType.NavigationRail
        } else {
            NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
        },
        navigationSuiteItems = {
            if (isShort) {
                item(
                    icon = { Icon(Icons.Filled.Book, contentDescription = "ノートを切り替え") },
                    label = { Text(currentNote?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    selected = currentDestination == AppDestinations.NOTE,
                    onClick = { viewModel.navigateTo(AppDestinations.NOTE.route) }
                )
            }
            AppDestinations.entries.filter { it.icon != null }.forEach { dest ->
                item(
                    icon = {
                        Icon(
                            dest.icon!!,
                            contentDescription = dest.label
                        )
                    },
                    label = { Text(dest.label) },
                    selected = dest == currentDestination,
                    onClick = {
                        viewModel.navigateTo(dest.route)
                    }
                )
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                if (!isShort &&
                    currentDestination != AppDestinations.EDIT_STAMP &&
                    currentDestination != AppDestinations.STAMP_ADD
                ) {
                    TopAppBar(
                        title = {
                            Row(
                                modifier = Modifier.clickable { viewModel.navigateTo(AppDestinations.NOTE.route) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Book,
                                    contentDescription = "ノート選択"
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(currentNote?.name ?: "")
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = "ノートを切り替え"
                                )
                            }
                        },
                        actions = {
                            if (currentUser != null) {
                                AsyncImage(
                                    model = currentUser?.photoUrl,
                                    contentDescription = "User profile picture",
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.navigateTo(AppDestinations.SETTINGS.route) },
                                    contentScale = ContentScale.Crop,
                                    error = painterResource(id = R.drawable.ic_launcher_foreground),
                                    placeholder = painterResource(id = R.drawable.ic_launcher_foreground)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        ) { innerPadding ->
            if (currentNote != null) {
                RyoikumemoNavHost(navController, viewModel, container, Modifier.padding(innerPadding))
            }
        }
    }
}
