package com.example.myfoodtracker.presentation.ui.calendar

import android.content.DialogInterface
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.setFragmentResult
import com.example.myfoodtracker.R
import com.example.myfoodtracker.databinding.FragmentDailyEntryBottomSheetBinding
import com.example.myfoodtracker.domain.model.DailyEntryOptions
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.presentation.viewmodel.DailyEntryUiState
import com.example.myfoodtracker.presentation.viewmodel.DailyEntryViewModel
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.time.LocalDate

class DailyEntryBottomSheet : BottomSheetDialogFragment() {

    private var _binding: FragmentDailyEntryBottomSheetBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DailyEntryViewModel by viewModel()

    private var targetDate: LocalDate? = null
    private var lastFormattedDate: LocalDate? = null
    private var isUpdatingFromState: Boolean = false
    private var hasAttachedListeners: Boolean = false

    override fun getTheme(): Int = R.style.ThemeOverlay_MyNotes_BottomSheetDialog

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetDate = arguments?.getString(ARG_DATE)?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDailyEntryBottomSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        val sheetDialog = dialog as? BottomSheetDialog ?: return
        val behavior = sheetDialog.behavior
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        behavior.skipCollapsed = true
        val windowHeight = requireActivity().windowManager.currentWindowMetrics.bounds.height()
        behavior.maxHeight = (windowHeight * 0.85f).toInt()
        behavior.maxWidth = resources.getDimensionPixelSize(R.dimen.bottom_sheet_max_width)

        if (isReduceMotionEnabled()) {
            sheetDialog.window?.setWindowAnimations(0)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val date = targetDate
        if (date == null) {
            dismissAllowingStateLoss()
            return
        }

        hasAttachedListeners = false
        setupImeInsets()
        viewModel.loadDate(date)
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
            if (!hasAttachedListeners) {
                hasAttachedListeners = true
                attachInputListeners()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (activity?.isChangingConfigurations != true) {
            commitAndNotifyIfNeeded()
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        if (activity?.isChangingConfigurations != true) {
            commitAndNotifyIfNeeded()
        }
        super.onDismiss(dialog)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        hasAttachedListeners = false
        lastFormattedDate = null
        _binding = null
    }

    private fun setupImeInsets() {
        val initialBottomPadding = binding.scrollDailyEntryContent.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.scrollDailyEntryContent) { scrollView, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            scrollView.updatePadding(bottom = initialBottomPadding + maxOf(ime.bottom, bars.bottom))
            insets
        }
    }

    private fun attachInputListeners() {
        binding.btnDone.setOnClickListener {
            commitAndNotifyIfNeeded()
            dismissAllowingStateLoss()
        }

        binding.switchPeriodActive.setOnCheckedChangeListener { _, isChecked ->
            if (!isUpdatingFromState) {
                viewModel.setPeriodActive(isChecked)
            }
        }

        binding.btnFlowSpotting.setOnClickListener {
            if (!isUpdatingFromState) viewModel.setFlowIntensity(FlowIntensity.SPOTTING)
        }
        binding.btnFlowLight.setOnClickListener {
            if (!isUpdatingFromState) viewModel.setFlowIntensity(FlowIntensity.LIGHT)
        }
        binding.btnFlowMedium.setOnClickListener {
            if (!isUpdatingFromState) viewModel.setFlowIntensity(FlowIntensity.MEDIUM)
        }
        binding.btnFlowHeavy.setOnClickListener {
            if (!isUpdatingFromState) viewModel.setFlowIntensity(FlowIntensity.HEAVY)
        }

        binding.chipMoodPleasant.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleMood(DailyEntryOptions.MOOD_PLEASANT)
        }
        binding.chipMoodNeutral.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleMood(DailyEntryOptions.MOOD_NEUTRAL)
        }
        binding.chipMoodUnpleasant.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleMood(DailyEntryOptions.MOOD_UNPLEASANT)
        }

        binding.chipSleepWellRested.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleSleepQuality(DailyEntryOptions.SLEEP_WELL_RESTED)
        }
        binding.chipSleepTired.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleSleepQuality(DailyEntryOptions.SLEEP_TIRED)
        }
        binding.chipEnergyHigh.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_HIGH)
        }
        binding.chipEnergyLow.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_LOW)
        }

        binding.chipSymptomCramps.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_CRAMPS)
        }
        binding.chipSymptomHeadache.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_HEADACHE)
        }
        binding.chipSymptomBloating.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_BLOATING)
        }
        binding.chipSymptomBackache.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_BACKACHE)
        }
        binding.chipSymptomTenderBreasts.setOnClickListener {
            if (!isUpdatingFromState) viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_TENDER_BREASTS)
        }

        binding.etFreeformNote.doAfterTextChanged { editable ->
            if (!isUpdatingFromState) {
                viewModel.setFreeformNote(editable?.toString().orEmpty())
            }
        }
    }

    private fun renderState(state: DailyEntryUiState) {
        isUpdatingFromState = true
        try {
            if (lastFormattedDate != state.date) {
                binding.tvEntryDate.text = DailyEntryDateFormatter.formatHeaderDate(state.date)
                lastFormattedDate = state.date
            }
            binding.switchPeriodActive.isChecked = state.isPeriodActive

            val periodCardBg = ContextCompat.getColor(
                requireContext(),
                if (state.isPeriodActive) R.color.period_predicted else R.color.surface_subtle
            )
            binding.cardPeriodSection.setCardBackgroundColor(periodCardBg)

            val flowVisibility = if (state.isPeriodActive) View.VISIBLE else View.GONE
            if (binding.layoutFlowSelector.visibility != flowVisibility) {
                binding.layoutFlowSelector.visibility = flowVisibility
            }

            val flowChipId = when (state.flowIntensity) {
                FlowIntensity.SPOTTING -> R.id.btn_flow_spotting
                FlowIntensity.LIGHT -> R.id.btn_flow_light
                FlowIntensity.MEDIUM -> R.id.btn_flow_medium
                FlowIntensity.HEAVY -> R.id.btn_flow_heavy
            }
            if (binding.chipGroupFlow.checkedChipId != flowChipId) {
                binding.chipGroupFlow.check(flowChipId)
            }

            binding.chipMoodPleasant.isChecked =
                state.mood.equals(DailyEntryOptions.MOOD_PLEASANT, ignoreCase = true)
            binding.chipMoodNeutral.isChecked =
                state.mood.equals(DailyEntryOptions.MOOD_NEUTRAL, ignoreCase = true)
            binding.chipMoodUnpleasant.isChecked =
                state.mood.equals(DailyEntryOptions.MOOD_UNPLEASANT, ignoreCase = true)

            binding.chipSleepWellRested.isChecked =
                state.sleepQuality.equals(DailyEntryOptions.SLEEP_WELL_RESTED, ignoreCase = true)
            binding.chipSleepTired.isChecked =
                state.sleepQuality.equals(DailyEntryOptions.SLEEP_TIRED, ignoreCase = true)
            binding.chipEnergyHigh.isChecked =
                state.energyLevel.equals(DailyEntryOptions.ENERGY_HIGH, ignoreCase = true)
            binding.chipEnergyLow.isChecked =
                state.energyLevel.equals(DailyEntryOptions.ENERGY_LOW, ignoreCase = true)

            binding.chipSymptomCramps.isChecked =
                state.symptoms.any { it.equals(DailyEntryOptions.SYMPTOM_CRAMPS, ignoreCase = true) }
            binding.chipSymptomHeadache.isChecked =
                state.symptoms.any { it.equals(DailyEntryOptions.SYMPTOM_HEADACHE, ignoreCase = true) }
            binding.chipSymptomBloating.isChecked =
                state.symptoms.any { it.equals(DailyEntryOptions.SYMPTOM_BLOATING, ignoreCase = true) }
            binding.chipSymptomBackache.isChecked =
                state.symptoms.any { it.equals(DailyEntryOptions.SYMPTOM_BACKACHE, ignoreCase = true) }
            binding.chipSymptomTenderBreasts.isChecked =
                state.symptoms.any { it.equals(DailyEntryOptions.SYMPTOM_TENDER_BREASTS, ignoreCase = true) }

            if (binding.etFreeformNote.text?.toString() != state.freeformNote) {
                binding.etFreeformNote.setText(state.freeformNote)
                binding.etFreeformNote.setSelection(state.freeformNote.length)
            }
        } finally {
            isUpdatingFromState = false
        }
    }

    private fun commitAndNotifyIfNeeded() {
        if (viewModel.commitChangesIfNeeded() && isAdded) {
            val date = targetDate ?: return
            setFragmentResult(
                REQUEST_KEY_SAVED,
                bundleOf(EXTRA_SAVED_DATE to date.toString())
            )
        }
    }

    private fun isReduceMotionEnabled(): Boolean {
        val scale = Settings.Global.getFloat(
            requireContext().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        return scale == 0f
    }

    companion object {
        const val TAG = "DailyEntryBottomSheet"
        const val REQUEST_KEY_SAVED = "daily_entry_saved"
        const val EXTRA_SAVED_DATE = "saved_date"
        private const val ARG_DATE = "arg_date"

        fun newInstance(date: LocalDate): DailyEntryBottomSheet =
            DailyEntryBottomSheet().apply {
                arguments = bundleOf(ARG_DATE to date.toString())
            }
    }
}
