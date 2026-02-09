package ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.example.proyectoenero.R;
import com.example.proyectoenero.databinding.FragmentDetalleBinding;

import java.util.List;

import api.Resource;
import data.Pelicula;
import data.Serie;
import data.Video;
import sharedPreferences.PreferencesRepository;
import viewmodel.TmdbViewModel;

public class DetalleFragment extends Fragment {

    private FragmentDetalleBinding binding;
    private TmdbViewModel viewModel;
    private String currentVideoKey = null;
    private PreferencesRepository prefs;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentDetalleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        prefs = new PreferencesRepository(requireContext());

        viewModel = new ViewModelProvider(requireActivity()).get(TmdbViewModel.class);

        if (getArguments() != null) {
            int id = getArguments().getInt("id");
            boolean esPelicula = getArguments().getBoolean("esPelicula");

            if (esPelicula) {
                viewModel.seleccionarPelicula(id);
                viewModel.peliculaSeleccionada.observe(getViewLifecycleOwner(), resource -> {
                    if (resource != null) {
                        switch (resource.status) {
                            case LOADING:
                                binding.progressLoading.setVisibility(View.VISIBLE);
                                break;
                            case SUCCESS:
                                binding.progressLoading.setVisibility(View.GONE);
                                mostrarPelicula(resource.data);
                                break;
                            case ERROR:
                                binding.progressLoading.setVisibility(View.GONE);
                                Toast.makeText(getContext(), resource.message, Toast.LENGTH_SHORT).show();
                                break;
                        }
                    }
                });

                // Observamos los videos para el trailer
                viewModel.videos.observe(getViewLifecycleOwner(), resource -> {
                    if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                        configurarTrailer(resource.data);
                    }
                });

            } else {
                // Es Serie
                viewModel.seleccionarSerie(id);
                viewModel.serieSeleccionada.observe(getViewLifecycleOwner(), resource -> {
                    if (resource != null) {
                        switch (resource.status) {
                            case LOADING:
                                binding.progressLoading.setVisibility(View.VISIBLE);
                                break;
                            case SUCCESS:
                                binding.progressLoading.setVisibility(View.GONE);
                                mostrarSerie(resource.data);
                                break;
                            case ERROR:
                                binding.progressLoading.setVisibility(View.GONE);
                                Toast.makeText(getContext(), resource.message, Toast.LENGTH_SHORT).show();
                                break;
                        }
                    }
                });

                viewModel.videos.observe(getViewLifecycleOwner(), resource -> {
                    if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                        configurarTrailer(resource.data);
                    }
                });
            }
        }

        binding.btnVerTrailer.setOnClickListener(v -> {
            if (currentVideoKey != null) {
                abrirYoutube(currentVideoKey);
            } else {
                Toast.makeText(getContext(), "Tráiler no disponible", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void configurarTrailer(List<Video> videos) {
        boolean encontrado = false;
        for (Video v : videos) {
            if ("YouTube".equals(v.getSite()) && "Trailer".equals(v.getType())) {
                currentVideoKey = v.getKey();
                binding.btnVerTrailer.setEnabled(true);
                binding.btnVerTrailer.setText("VER TRÁILER");
                encontrado = true;
                break;
            }
        }
        if (!encontrado) {
            binding.btnVerTrailer.setEnabled(false);
            binding.btnVerTrailer.setText("NO DISPONIBLE");
        }
    }

    private void mostrarPelicula(Pelicula p) {
        if (p == null) return;

        binding.tvDetalleTitulo.setText(p.getTitle());
        binding.tvDetalleDescripcion.setText(p.getOverview());
        binding.tvDetalleSubtitulo.setText("Pelicula •");

        boolean soloWifi = prefs.isSoloWifi();
        boolean hayWifi = isWifiConnected(requireContext());

        String imagenPath = p.getBackdropPath() != null ? p.getBackdropPath() : p.getPosterPath();

        if (imagenPath != null) {
            if (soloWifi && !hayWifi) {
                // Sin imagen si no hay wifi
                binding.imgDetalleFondo.setImageResource(android.R.drawable.ic_menu_gallery);
            } else {
                // Carga normal
                Glide.with(this)
                        .load("https://image.tmdb.org/t/p/w780" + imagenPath)
                        .into(binding.imgDetalleFondo);
            }
        }
    }

    private void mostrarSerie(Serie s) {
        if (s == null) return;

        binding.tvDetalleTitulo.setText(s.getName());
        binding.tvDetalleDescripcion.setText(s.getOverview());
        binding.tvDetalleSubtitulo.setText("Serie • " );

        boolean soloWifi = prefs.isSoloWifi();
        boolean hayWifi = isWifiConnected(requireContext());

        String imagenPath = s.getBackdropPath() != null ? s.getBackdropPath() : s.getPosterPath();

        if (imagenPath != null) {
            if (soloWifi && !hayWifi) {
                binding.imgDetalleFondo.setImageResource(android.R.drawable.ic_menu_gallery);
            } else {
                Glide.with(this)
                        .load("https://image.tmdb.org/t/p/w780" + imagenPath)
                        .into(binding.imgDetalleFondo);
            }
        }
    }

    private void abrirYoutube(String key) {
        try {
            Intent appIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:" + key));
            startActivity(appIntent);
        } catch (ActivityNotFoundException ex) {
            Intent webIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + key));
            startActivity(webIntent);
        }
    }
    private boolean isWifiConnected(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.getType() == ConnectivityManager.TYPE_WIFI;
        }
        return false;
    }
}