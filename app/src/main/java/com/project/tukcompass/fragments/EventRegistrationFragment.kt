package com.project.tukcompass.fragments

import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.datepicker.MaterialDatePicker
import com.project.tukcompass.R
import com.project.tukcompass.databinding.FragmentEventRegistrationBinding
import com.project.tukcompass.models.EventRequest
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.utills.avoidKeyboard
import com.project.tukcompass.viewModels.HomeViewModel
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@AndroidEntryPoint
class EventRegistrationFragment : Fragment() {

    private lateinit var binding: FragmentEventRegistrationBinding
    private val viewModel: HomeViewModel by viewModels()
    private var imageUri: Uri? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            imageUri = it
            binding.imagePreview.setImageURI(it)
            binding.imagePreview.visibility = View.VISIBLE
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentEventRegistrationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Lift the form above the keyboard
        binding.root.avoidKeyboard()

        binding.dateTxt.setOnClickListener {
            hideKeyboard()

            val datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Select Date")
                .build()

            datePicker.addOnPositiveButtonClickListener { millis ->
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    .format(Date(millis))
                binding.dateTxt.setText(date)
            }

            datePicker.show(parentFragmentManager, "DATE_PICKER")
        }

        binding.timeTxt.setOnClickListener {
            hideKeyboard()

            val cal = Calendar.getInstance()
            TimePickerDialog(
                requireContext(),
                { _, hourOfDay, minute ->
                    binding.timeTxt.setText(String.format("%02d:%02d", hourOfDay, minute))
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true
            ).show()
        }

        binding.uploadFile.setOnClickListener {
            hideKeyboard()
            pickImageLauncher.launch("image/*")
        }

        binding.buttonBack.setOnClickListener {
            findNavController().popBackStack()
        }

        // Observe the event-creation result, not the event-list result.
        viewModel.addEventResult.observe(viewLifecycleOwner) { response ->
            when (response) {
                is Resource.Loading -> {
                    binding.submitBtn.isEnabled = false
                }

                is Resource.Success -> {
                    binding.submitBtn.isEnabled = true
                    Toast.makeText(
                        requireContext(),
                        "Event created successfully!",
                        Toast.LENGTH_SHORT
                    ).show()
                    findNavController().navigate(R.id.eventsFragment)
                }

                is Resource.Error -> {
                    binding.submitBtn.isEnabled = true
                    Toast.makeText(
                        requireContext(),
                        response.message ?: "Event creation failed",
                        Toast.LENGTH_LONG
                    ).show()
                }

                else -> {
                    binding.submitBtn.isEnabled = true
                }
            }
        }

        binding.submitBtn.setOnClickListener {
            val title = binding.titleTxt.text.toString().trim()
            val desc = binding.descriptionTxt.text.toString().trim()
            val loc = binding.locationTxt.text.toString().trim()
            val date = binding.dateTxt.text.toString().trim()
            val time = binding.timeTxt.text.toString().trim()

            if (title.isEmpty() || desc.isEmpty() || loc.isEmpty() || date.isEmpty() || time.isEmpty()) {
                Toast.makeText(requireContext(), "Fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (imageUri == null) {
                Toast.makeText(requireContext(), "Please select an event image", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val event = EventRequest(
                title = title,
                description = desc,
                location = loc,
                date = date,
                time = time
            )

            binding.submitBtn.isEnabled = false
            viewModel.addEvent(event, imageUri, requireContext())
        }
    }

    // Close the keyboard before a picker opens, so it doesn't sit behind the dialog
    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.root.windowToken, 0)
        binding.root.findFocus()?.clearFocus()
    }
}