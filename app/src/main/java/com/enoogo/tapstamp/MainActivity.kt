package com.enoogo.tapstamp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.enoogo.tapstamp.data.DataStoreActiveCategoryStore
import com.enoogo.tapstamp.data.TapstampDatabase
import com.enoogo.tapstamp.data.RoomLogEntryRepository
import com.enoogo.tapstamp.ui.TapstampScreen
import com.enoogo.tapstamp.ui.TapstampViewModel
import com.enoogo.tapstamp.ui.theme.TapstampTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val database = TapstampDatabase.getInstance(applicationContext)
        val repository = RoomLogEntryRepository(
            dao = database.logEntryDao(),
            categoryDao = database.categoryDao(),
        )
        val activeCategoryStore = DataStoreActiveCategoryStore(applicationContext)
        val factory = TapstampViewModel.Factory(
            repository = repository,
            activeCategoryStore = activeCategoryStore,
        )

        setContent {
            TapstampTheme {
                val viewModel: TapstampViewModel = viewModel(factory = factory)
                TapstampScreen(viewModel = viewModel)
            }
        }
    }
}
