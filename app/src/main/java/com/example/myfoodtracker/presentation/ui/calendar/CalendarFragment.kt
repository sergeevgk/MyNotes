package com.example.myfoodtracker.presentation.ui.calendar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.myfoodtracker.R
import com.example.myfoodtracker.databinding.FragmentCalendarBinding
import com.example.myfoodtracker.domain.repository.SessionRepository
import org.koin.android.ext.android.inject

/**
 * Default landing destination for the Calendar / Notes tab.
 * Full month grid, period pill bars, and status dots are implemented in Epic 3.
 */
class CalendarFragment : Fragment() {

    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!

    private val sessionRepository: SessionRepository by inject()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (sessionRepository.getActiveProfile() == null) {
            findNavController().navigate(R.id.action_calendarFragment_to_passcodeAuthFragment)
            return
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
