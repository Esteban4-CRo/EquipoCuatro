package com.dogapp.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.databinding.DataBindingUtil
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.dogapp.R
import com.dogapp.databinding.FragmentLoginBinding
import com.dogapp.viewmodel.AuthViewModel
import com.dogapp.viewmodel.SessionViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LoginFragment : Fragment(R.layout.fragment_login) {
    private val session: SessionViewModel by activityViewModels()
    private val model: AuthViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DataBindingUtil.bind<FragmentLoginBinding>(view)!!
        binding.lifecycleOwner = viewLifecycleOwner
        binding.viewModel = model

        binding.register.setOnClickListener {
            if (findNavController().currentDestination?.id == R.id.loginFragment) {
                findNavController().navigate(R.id.login_to_register)
            }
        }

        requireActivity()
            .onBackPressedDispatcher
            .addCallback(
                viewLifecycleOwner,
                object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        requireActivity().finish()
                    }
                },
            )

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    model.authenticated.collect { ok ->
                        if (ok) {
                            session.authenticated = true
                            model.authenticated.value = false
                            if (findNavController().currentDestination?.id == R.id.loginFragment) {
                                findNavController().navigate(R.id.login_to_home)
                            }
                        }
                    }
                }
                launch {
                    model.errorEvent.collect { error ->
                        if (error != null) {
                            val fallbackResId =
                                when (error) {
                                    AuthViewModel.AuthError.LOGIN -> R.string.login_failed
                                    AuthViewModel.AuthError.REGISTER -> R.string.register_failed
                                }
                            val message = model.errorMessage.value ?: getString(fallbackResId)
                            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                            model.errorEvent.value = null
                            model.errorMessage.value = null
                        }
                    }
                }
            }
        }
    }
}
