package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.model.Cliente;
import com.agroveterinaria.gestion.repository.ClienteRepository;
import com.agroveterinaria.gestion.service.ClienteService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ClienteServiceImpl implements ClienteService {

    private final ClienteRepository clienteRepository;

    @Override
    public Page<Cliente> listarPaginado(Pageable pageable) {
        return clienteRepository.findAll(pageable);
    }

    @Override
    public List<Cliente> buscarPorNombreOTelefono(String termino) {
        return clienteRepository.findByNombreCompletoContainingIgnoreCaseOrTelefonoContaining(termino, termino);
    }

    @Override
    @Transactional
    public Cliente guardar(Cliente cliente) {
        if (cliente.getDeudaActual() == null) {
            cliente.setDeudaActual(BigDecimal.ZERO);
        }
        return clienteRepository.save(cliente);
    }

    @Override
    @Transactional
    public Cliente actualizar(Long id, Cliente datos) {
        Cliente clienteExistente = clienteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cliente no encontrado"));

        clienteExistente.setNombreCompleto(datos.getNombreCompleto());
        clienteExistente.setTelefono(datos.getTelefono());
        clienteExistente.setLimiteCredito(datos.getLimiteCredito());

        return clienteRepository.save(clienteExistente);
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        clienteRepository.deleteById(id);
    }
}