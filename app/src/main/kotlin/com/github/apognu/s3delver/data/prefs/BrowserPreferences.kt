package com.github.apognu.s3delver.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.github.apognu.s3delver.data.s3.SortField
import com.github.apognu.s3delver.data.s3.SortOrder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class BrowserPreferences @Inject constructor(
  @ApplicationContext context: Context,
) {
  private val prefs = context.getSharedPreferences("browser", Context.MODE_PRIVATE)

  private val _sort = MutableStateFlow(
    SortOrder(
      field = prefs.getString(KEY_SORT_FIELD, null)
        ?.let { name -> SortField.entries.find { it.name == name } }
        ?: SortField.Name,
      descending = prefs.getBoolean(KEY_SORT_DESCENDING, false),
    ),
  )

  val sort: StateFlow<SortOrder> = _sort.asStateFlow()

  fun setSort(order: SortOrder) {
    _sort.value = order

    prefs.edit {
      putString(KEY_SORT_FIELD, order.field.name)
      putBoolean(KEY_SORT_DESCENDING, order.descending)
    }
  }

  private companion object {
    const val KEY_SORT_FIELD = "sort_field"
    const val KEY_SORT_DESCENDING = "sort_descending"
  }
}
