package com.example.myfoodtracker.presentation.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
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
    private var isPromptShowing = false
    private var hasAutoPrompted = false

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

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    requireActivity().moveTaskToBack(true)
                }
            }
        )

        binding.btnUnlock.setOnClickListener { launchBiometricPrompt() }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            when (state) {
                is PasscodeAuthState.Locked -> {
                    if (!hasAutoPrompted) {
                        hasAutoPrompted = true
                        launchBiometricPrompt()
                    }
                }
                is PasscodeAuthState.Authenticated -> {
                    if (findNavController().currentDestination?.id == R.id.passcodeAuthFragment) {
                        findNavController().navigate(R.id.action_passcodeAuthFragment_to_calendarFragment)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkLockState()
    }

    private fun launchBiometricPrompt() {
        if (isPromptShowing) return
        val biometricManager = BiometricManager.from(requireContext())
        if (biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS) != BiometricManager.BIOMETRIC_SUCCESS) {
            viewModel.onDeviceSecurityUnavailable()
            return
        }

        isPromptShowing = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(requireContext()),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isPromptShowing = false
                    viewModel.onUnlockSucceeded()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    isPromptShowing = false
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.auth_biometric_title))
            .setSubtitle(getString(R.string.auth_biometric_subtitle))
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()
        prompt.authenticate(promptInfo)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        isPromptShowing = false
        hasAutoPrompted = false
        _binding = null
    }

    companion object {
        private const val ALLOWED_AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    }
}
