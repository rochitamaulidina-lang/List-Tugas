package id.ac.stmi.listtugas

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Adapter RecyclerView untuk menampilkan daftar tugas kuliah.
 */
class TaskAdapter(
    private var taskList: List<Task>,
    private val onToggleDone: (Task, Boolean) -> Unit,
    private val onEdit: (Task) -> Unit,
    private val onDelete: (Task) -> Unit
) : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))

    fun updateTasks(newTasks: List<Task>) {
        taskList = newTasks
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_task, parent, false)
        return TaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val task = taskList[position]
        holder.bind(task)
    }

    override fun getItemCount(): Int = taskList.size

    inner class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cbDone: CheckBox = itemView.findViewById(R.id.cbDone)
        private val tvTaskTitle: TextView = itemView.findViewById(R.id.tvTaskTitle)
        private val tvCourse: TextView = itemView.findViewById(R.id.tvCourse)
        private val tvDeadline: TextView = itemView.findViewById(R.id.tvDeadline)
        private val btnEdit: ImageButton = itemView.findViewById(R.id.btnEdit)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)

        fun bind(task: Task) {
            tvTaskTitle.text = task.title

            if (task.course.isNotBlank()) {
                tvCourse.text = task.course
                tvCourse.visibility = View.VISIBLE
            } else {
                tvCourse.visibility = View.GONE
            }

            if (task.deadline > 0) {
                tvDeadline.text = dateFormat.format(Date(task.deadline))
            } else {
                tvDeadline.text = "Tanpa deadline"
            }

            // Visual penanda jika tugas selesai (teks dicoret & redup)
            if (task.isDone) {
                tvTaskTitle.paintFlags = tvTaskTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                tvTaskTitle.alpha = 0.6f
                tvCourse.alpha = 0.6f
            } else {
                tvTaskTitle.paintFlags = tvTaskTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                tvTaskTitle.alpha = 1.0f
                tvCourse.alpha = 1.0f
            }

            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = task.isDone
            cbDone.setOnCheckedChangeListener { _, isChecked ->
                onToggleDone(task, isChecked)
            }

            btnEdit.setOnClickListener { onEdit(task) }
            btnDelete.setOnClickListener { onDelete(task) }
        }
    }
}
