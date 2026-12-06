package id.ac.stmi.listtugas

import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Model data Task untuk menyimpan informasi tugas kuliah di Firestore.
 */
data class Task(
    @get:Exclude @set:Exclude var id: String = "",
    var title: String = "",
    var course: String = "",
    var deadline: Long = 0L,
    @get:PropertyName("isDone") @set:PropertyName("isDone") var isDone: Boolean = false,
    var userId: String = "",
    var createdAt: Long = 0L
)
