package com.example.myfoodtracker.presentation.ui.auth

import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.myfoodtracker.R
import com.example.myfoodtracker.databinding.FragmentPasscodeAuthBinding
import com.example.myfoodtracker.presentation.viewmodel.PasscodeAuthState
import com.example.myfoodtracker.presentation.viewmodel.PasscodeAuthViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class PasscodeAuthFragment : Fragment() {

    private var _binding: FragmentPasscodeAuthBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PasscodeAuthViewModel by viewModel()

    private val enteredPin = StringBuilder()
    private var lockoutTimer: CountDownTimer? = null
    private var lockoutRemainingSeconds = 0
    private var isErrorState = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPasscodeAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Pressing Back on Passcode Lock Screen exits/minimizes the app without
        // revealing any underlying screens (AC #4).
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    requireActivity().moveTaskToBack(true)
                }
            }
        )

        setupKeypad()
        updatePinDots()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadProfiles()
    }

    override fun onStop() {
        super.onStop()
        lockoutTimer?.cancel()
        lockoutTimer = null
    }

    private fun setupKeypad() {
        val digitButtons = listOf(
            binding.btnDigit0 to '0',
            binding.btnDigit1 to '1',
            binding.btnDigit2 to '2',
            binding.btnDigit3 to '3',
            binding.btnDigit4 to '4',
            binding.btnDigit5 to '5',
            binding.btnDigit6 to '6',
            binding.btnDigit7 to '7',
            binding.btnDigit8 to '8',
            binding.btnDigit9 to '9'
        )
        digitButtons.forEach { (button, digit) ->
            button.setOnClickListener { onDigitPressed(digit) }
        }
        binding.btnBackspace.setOnClickListener { onBackspacePressed() }
    }

    private fun onDigitPressed(digit: Char) {
        if (lockoutTimer != null) return
        if (isErrorState) {
            isErrorState = false
            enteredPin.clear()
            binding.tvPasscodeError.visibility = View.INVISIBLE
            viewModel.clearError()
        }
        if (enteredPin.length >= PIN_LENGTH) return

        enteredPin.append(digit)
        updatePinDots()

        if (enteredPin.length == PIN_LENGTH) {
            viewModel.authenticate(enteredPin.toString())
        }
    }

    private fun onBackspacePressed() {
        if (lockoutTimer != null) return
        if (isErrorState) {
            isErrorState = false
            enteredPin.clear()
            binding.tvPasscodeError.visibility = View.INVISIBLE
            viewModel.clearError()
            updatePinDots()
            return
        }
        if (enteredPin.isNotEmpty()) {
            enteredPin.deleteCharAt(enteredPin.length - 1)
            updatePinDots()
        }
    }

    private fun updatePinDots() {
        val dots = listOf(binding.dot1, binding.dot2, binding.dot3, binding.dot4)
        dots.forEachIndexed { index, view ->
            val drawableRes = when {
                isErrorState -> R.drawable.bg_pin_dot_error
                index < enteredPin.length -> R.drawable.bg_pin_dot_filled
                else -> R.drawable.bg_pin_dot_empty
            }
            view.setBackgroundResource(drawableRes)
        }
        binding.pinDotsContainer.contentDescription = if (isErrorState) {
            getString(R.string.auth_error_incorrect_passcode)
        } else {
            getString(R.string.a11y_pin_dots_progress, enteredPin.length)
        }
    }

    private fun setKeypadEnabled(enabled: Boolean) {
        binding.btnDigit0.isEnabled = enabled
        binding.btnDigit1.isEnabled = enabled
        binding.btnDigit2.isEnabled = enabled
        binding.btnDigit3.isEnabled = enabled
        binding.btnDigit4.isEnabled = enabled
        binding.btnDigit5.isEnabled = enabled
        binding.btnDigit6.isEnabled = enabled
        binding.btnDigit7.isEnabled = enabled
        binding.btnDigit8.isEnabled = enabled
        binding.btnDigit9.isEnabled = enabled
        binding.btnBackspace.isEnabled = enabled
    }

    private fun observeViewModel() {
        viewModel.state.observe(viewLifecycleOwner) { state ->
            if (state !is PasscodeAuthState.Content) {
                cancelLockoutCountdown()
            }
            when (state) {
                is PasscodeAuthState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    setKeypadEnabled(false)
                }
                is PasscodeAuthState.NoProfiles -> {
                    binding.progressBar.visibility = View.GONE
                    if (findNavController().currentDestination?.id == R.id.passcodeAuthFragment) {
                        val navOptions = NavOptions.Builder()
                            .setPopUpTo(R.id.passcodeAuthFragment, true)
                            .build()
                        findNavController().navigate(
                            R.id.action_passcodeAuthFragment_to_profileSetupFragment,
                            null,
                            navOptions
                        )
                    }
                }
                is PasscodeAuthState.Content -> {
                    binding.progressBar.visibility =
                        if (state.isAuthenticating) View.VISIBLE else View.GONE

                    if (state.lockoutRemainingSeconds == 0 && lockoutTimer != null) {
                        cancelLockoutCountdown()
                    }

                    if (lockoutTimer != null) {
                        setKeypadEnabled(false)
                        updateLockoutError()
                    } else if (state.lockoutRemainingSeconds > 0) {
                        enteredPin.clear()
                        isErrorState = true
                        updatePinDots()
                        setKeypadEnabled(false)
                        startLockoutCountdown(state.lockoutRemainingSeconds)
                    } else {
                        setKeypadEnabled(!state.isAuthenticating)
                        if (state.passcodeError != null) {
                            enteredPin.clear()
                            isErrorState = true
                            updatePinDots()
                            binding.tvPasscodeError.text = getString(R.string.auth_error_incorrect_passcode)
                            binding.tvPasscodeError.visibility = View.VISIBLE
                        } else {
                            if (!state.isAuthenticating && enteredPin.length >= PIN_LENGTH) {
                                enteredPin.clear()
                            }
                            isErrorState = false
                            binding.tvPasscodeError.visibility = View.INVISIBLE
                            updatePinDots()
                        }
                    }
                }
                is PasscodeAuthState.Authenticated -> {
                    binding.progressBar.visibility = View.GONE
                    enteredPin.clear()
                    if (findNavController().currentDestination?.id == R.id.passcodeAuthFragment) {
                        findNavController().navigate(R.id.action_passcodeAuthFragment_to_calendarFragment)
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        lockoutTimer?.cancel()
        lockoutTimer = null
        enteredPin.clear()
        _binding = null
    }

    private fun cancelLockoutCountdown() {
        lockoutTimer?.cancel()
        lockoutTimer = null
        lockoutRemainingSeconds = 0
        if (_binding != null) {
            binding.tvPasscodeError.visibility = View.INVISIBLE
        }
    }

    private fun startLockoutCountdown(seconds: Int) {
        if (seconds <= 0) return
        lockoutTimer?.cancel()
        lockoutRemainingSeconds = seconds
        updateLockoutError()
        lockoutTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                lockoutRemainingSeconds = ((millisUntilFinished + 999) / 1000).toInt().coerceAtLeast(1)
                updateLockoutError()
            }

            override fun onFinish() {
                lockoutTimer = null
                lockoutRemainingSeconds = 0
                isErrorState = false
                if (_binding != null) {
                    binding.tvPasscodeError.visibility = View.INVISIBLE
                    updatePinDots()
                    setKeypadEnabled(true)
                }
                viewModel.clearLockout()
            }
        }.start()
    }

    private fun updateLockoutError() {
        binding.tvPasscodeError.text =
            getString(R.string.auth_error_lockout, lockoutRemainingSeconds)
        binding.tvPasscodeError.visibility = View.VISIBLE
    }

    companion object {
        private const val PIN_LENGTH = 4
    }
}
