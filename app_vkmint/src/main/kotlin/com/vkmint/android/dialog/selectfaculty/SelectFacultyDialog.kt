package com.vkmint.android.dialog.selectfaculty

import android.app.Dialog
import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vkmint.android.Extra
import com.vkmint.android.R
import com.vkmint.android.dialog.base.AccountDependencyDialogFragment
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IDatabaseInteractor
import com.vkmint.android.fragment.search.filteredit.FilterEditFragment
import com.vkmint.android.model.database.Faculty
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class SelectFacultyDialog : AccountDependencyDialogFragment(), FacultiesAdapter.Listener {
    private var facultyId = 0
    private var mDatabaseInteractor: IDatabaseInteractor =
        InteractorFactory.database
    private var mData: ArrayList<Faculty>? = null
    private var mAdapter: FacultiesAdapter? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        facultyId = requireArguments().getInt(Extra.FACULTY_ID)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val root = View.inflate(requireActivity(), R.layout.dialog_simple_recycler_view, null)
        val mRecyclerView: RecyclerView = root.findViewById(R.id.list)
        mRecyclerView.layoutManager =
            LinearLayoutManager(requireActivity(), RecyclerView.VERTICAL, false)
        var firstRun = false
        if (mData == null) {
            mData = ArrayList()
            firstRun = true
        }
        mAdapter = FacultiesAdapter(mData ?: emptyList())
        mAdapter?.setListener(this)
        mRecyclerView.adapter = mAdapter
        if (firstRun) {
            request(0)
        }
        return MaterialAlertDialogBuilder(requireActivity())
            .setTitle(R.string.faculty)
            .setView(root)
            .setNegativeButton(R.string.button_cancel, null)
            .create()
    }

    private fun request(offset: Int) {
        appendJob(
            mDatabaseInteractor.getFaculties(accountId, facultyId, COUNT_PER_REQUEST, offset)
                .fromIOToMain { faculties ->
                    onDataReceived(
                        offset,
                        faculties
                    )
                })
    }

    private fun onDataReceived(offset: Int, faculties: List<Faculty>) {
        if (offset == 0) {
            mData?.clear()
        }
        mData?.addAll(faculties)
        mAdapter?.notifyDataSetChanged()
    }

    override fun onClick(faculty: Faculty) {
        val intent = Bundle()
        intent.putParcelable(Extra.FACULTY, faculty)
        intent.putInt(Extra.ID, faculty.id)
        intent.putString(Extra.TITLE, faculty.title)
        if (arguments != null) {
            intent.putAll(arguments)
        }
        parentFragmentManager.setFragmentResult(FilterEditFragment.REQUEST_FILTER_OPTION, intent)
        dismiss()
    }

    companion object {
        private const val COUNT_PER_REQUEST = 1000
        fun newInstance(aid: Long, facultyId: Int, additional: Bundle?): SelectFacultyDialog {
            val args = additional ?: Bundle()
            args.putInt(Extra.FACULTY_ID, facultyId)
            args.putLong(Extra.ACCOUNT_ID, aid)
            val selectCityDialog = SelectFacultyDialog()
            selectCityDialog.arguments = args
            return selectCityDialog
        }
    }
}