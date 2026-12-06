package id.ac.stmi.listtugas

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Activity utama untuk manajemen tugas kuliah (CRUD Firestore Realtime, Filtering, FCM).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var listenerRegistration: ListenerRegistration? = null

    private lateinit var tvUserEmail: TextView
    private lateinit var btnLogout: ImageButton
    private lateinit var cgFilter: ChipGroup
    private lateinit var rvTasks: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var layoutEmptyState: LinearLayout
    private lateinit var tvEmptyTitle: TextView
    private lateinit var tvEmptySubtitle: TextView
    private lateinit var fabAddTask: FloatingActionButton

    private lateinit var taskAdapter: TaskAdapter
    private val allTaskList = mutableListOf<Task>()
    private var currentFilterMode = FILTER_ALL

    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            fetchFCMToken()
        } else {
            Log.w("FCMToken", "Izin notifikasi ditolak oleh pengguna.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser

        if (currentUser == null) {
            navigateToLogin()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        db = FirebaseFirestore.getInstance()

        tvUserEmail = findViewById(R.id.tvUserEmail)
        btnLogout = findViewById(R.id.btnLogout)
        cgFilter = findViewById(R.id.cgFilter)
        rvTasks = findViewById(R.id.rvTasks)
        progressBar = findViewById(R.id.progressBarMain)
        layoutEmptyState = findViewById(R.id.layoutEmptyState)
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle)
        tvEmptySubtitle = findViewById(R.id.tvEmptySubtitle)
        fabAddTask = findViewById(R.id.fabAddTask)

        tvUserEmail.text = currentUser.email ?: "Pengguna"

        btnLogout.setOnClickListener {
            auth.signOut()
            navigateToLogin()
        }

        setupRecyclerView()
        setupFilterChips()

        fabAddTask.setOnClickListener {
            showTaskDialog(null)
        }

        checkNotificationPermission()
        listenToFirestoreTasks(currentUser.uid)
    }

    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    private fun setupRecyclerView() {
        taskAdapter = TaskAdapter(
            taskList = emptyList(),
            onToggleDone = { task, isChecked ->
                updateTaskStatus(task, isChecked)
            },
            onEdit = { task ->
                showTaskDialog(task)
            },
            onDelete = { task ->
                confirmDeleteTask(task)
            }
        )
        rvTasks.layoutManager = LinearLayoutManager(this)
        rvTasks.adapter = taskAdapter
    }

    private fun setupFilterChips() {
        cgFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            if (checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            currentFilterMode = when (checkedIds.first()) {
                R.id.chipPending -> FILTER_PENDING
                R.id.chipDone -> FILTER_DONE
                else -> FILTER_ALL
            }
            applyFilterAndSorting()
        }
    }

    private fun listenToFirestoreTasks(uid: String) {
        progressBar.visibility = View.VISIBLE

        listenerRegistration = db.collection("tasks")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snapshot, error ->
                progressBar.visibility = View.GONE
                if (error != null) {
                    Log.e("MainActivity", "Gagal mengambil data Firestore: ${error.message}", error)
                    Toast.makeText(this, "Gagal memuat data tugas", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                allTaskList.clear()
                if (snapshot != null) {
                    for (doc in snapshot.documents) {
                        val task = doc.toObject(Task::class.java)
                        if (task != null) {
                            task.id = doc.id
                            allTaskList.add(task)
                        }
                    }
                }
                applyFilterAndSorting()
            }
    }

    private fun applyFilterAndSorting() {
        // Urutkan di sisi aplikasi (deadline terdekat dulu)
        allTaskList.sortWith(compareBy<Task> {
            if (it.deadline > 0) it.deadline else Long.MAX_VALUE
        }.thenByDescending { it.createdAt })

        val filteredList = when (currentFilterMode) {
            FILTER_PENDING -> allTaskList.filter { !it.isDone }
            FILTER_DONE -> allTaskList.filter { it.isDone }
            else -> allTaskList
        }

        taskAdapter.updateTasks(filteredList)

        if (filteredList.isEmpty()) {
            rvTasks.visibility = View.GONE
            layoutEmptyState.visibility = View.VISIBLE

            when (currentFilterMode) {
                FILTER_PENDING -> {
                    tvEmptyTitle.text = "Semua Tugas Selesai!"
                    tvEmptySubtitle.text = "Tidak ada tugas yang belum dikerjakan."
                }
                FILTER_DONE -> {
                    tvEmptyTitle.text = "Belum Ada Tugas Selesai"
                    tvEmptySubtitle.text = "Selesaikan tugas Anda untuk menampilkannya di sini."
                }
                else -> {
                    tvEmptyTitle.text = "Belum Ada Tugas"
                    tvEmptySubtitle.text = "Klik tombol + untuk menambah tugas baru."
                }
            }
        } else {
            rvTasks.visibility = View.VISIBLE
            layoutEmptyState.visibility = View.GONE
        }
    }

    private fun showTaskDialog(taskToEdit: Task?) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_task, null)
        val tvDialogTitle = dialogView.findViewById<TextView>(R.id.tvDialogTitle)
        val etTaskTitle = dialogView.findViewById<TextInputEditText>(R.id.etTaskTitle)
        val etTaskCourse = dialogView.findViewById<TextInputEditText>(R.id.etTaskCourse)
        val etTaskDeadline = dialogView.findViewById<TextInputEditText>(R.id.etTaskDeadline)

        val calendar = Calendar.getInstance()
        var selectedDeadlineMs: Long = taskToEdit?.deadline ?: 0L

        if (taskToEdit != null) {
            tvDialogTitle.text = "Edit Tugas"
            etTaskTitle.setText(taskToEdit.title)
            etTaskCourse.setText(taskToEdit.course)
            if (taskToEdit.deadline > 0) {
                calendar.timeInMillis = taskToEdit.deadline
                etTaskDeadline.setText(dateFormat.format(Date(taskToEdit.deadline)))
            }
        } else {
            tvDialogTitle.text = "Tambah Tugas"
        }

        etTaskDeadline.setOnClickListener {
            val datePicker = DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    calendar.set(Calendar.YEAR, year)
                    calendar.set(Calendar.MONTH, month)
                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    calendar.set(Calendar.HOUR_OF_DAY, 23)
                    calendar.set(Calendar.MINUTE, 59)
                    calendar.set(Calendar.SECOND, 59)

                    selectedDeadlineMs = calendar.timeInMillis
                    etTaskDeadline.setText(dateFormat.format(Date(selectedDeadlineMs)))
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
            datePicker.show()
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("Simpan", null)
            .setNegativeButton("Batal") { dialogInterface, _ ->
                dialogInterface.dismiss()
            }
            .create()

        dialog.show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val title = etTaskTitle.text.toString().trim()
            val course = etTaskCourse.text.toString().trim()

            if (title.isEmpty()) {
                etTaskTitle.error = "Judul tugas tidak boleh kosong"
                etTaskTitle.requestFocus()
                return@setOnClickListener
            }

            val uid = auth.currentUser?.uid ?: return@setOnClickListener

            if (taskToEdit == null) {
                val newTaskMap = hashMapOf(
                    "title" to title,
                    "course" to course,
                    "deadline" to selectedDeadlineMs,
                    "isDone" to false,
                    "userId" to uid,
                    "createdAt" to System.currentTimeMillis()
                )

                db.collection("tasks")
                    .add(newTaskMap)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Tugas berhasil ditambahkan", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Gagal menambah tugas: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
            } else {
                val updateData = hashMapOf<String, Any>(
                    "title" to title,
                    "course" to course,
                    "deadline" to selectedDeadlineMs
                )

                db.collection("tasks").document(taskToEdit.id)
                    .update(updateData)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Tugas berhasil diperbarui", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Gagal memperbarui tugas: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    private fun updateTaskStatus(task: Task, isDone: Boolean) {
        db.collection("tasks").document(task.id)
            .update("isDone", isDone)
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal mengubah status: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun confirmDeleteTask(task: Task) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Tugas")
            .setMessage("Apakah Anda yakin ingin menghapus tugas '${task.title}'?")
            .setPositiveButton("Hapus") { _, _ ->
                db.collection("tasks").document(task.id)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Tugas telah dihapus", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Gagal menghapus tugas: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                fetchFCMToken()
            } else {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            fetchFCMToken()
        }
    }

    private fun fetchFCMToken() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                Log.d("FCMToken", "=== FCM TOKEN SUCCESS ===")
                Log.d("FCMToken", token)
                Log.d("FCMToken", "=========================")
            } else {
                Log.w("FCMToken", "Gagal mendapatkan token FCM", task.exception)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        listenerRegistration?.remove()
    }

    companion object {
        private const val FILTER_ALL = 0
        private const val FILTER_PENDING = 1
        private const val FILTER_DONE = 2
    }
}
