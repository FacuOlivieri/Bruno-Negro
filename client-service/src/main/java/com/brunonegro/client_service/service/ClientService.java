package com.brunonegro.client_service.service;

import com.brunonegro.client_service.dto.ClientDTO;
import com.brunonegro.client_service.dto.ClientForSaleResponseDTO;
import com.brunonegro.client_service.dto.ClientRequestDTO;
import com.brunonegro.client_service.dto.LoginDTO;
import com.brunonegro.client_service.exception.ClientNotFoundException;
import com.brunonegro.client_service.exception.EmailAlreadyExistsException;
import com.brunonegro.client_service.exception.InvalidCredentialsException;
import com.brunonegro.client_service.mapper.ClientMapper;
import com.brunonegro.client_service.model.Client;
import com.brunonegro.client_service.repository.IClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ClientService implements IClientService {

    @Autowired
    private IClientRepository clientRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ClientDTO> findAll() {
        return ClientMapper.toDtoList(clientRepository.findAll());
    }

    @Override
    @Transactional(readOnly = true)
    public ClientDTO findById(long id) {
        return getClientOrThrow(id);
    }

    @Override
    @Transactional(readOnly = true)
    public ClientForSaleResponseDTO findForSaleById(long id) {
        return clientRepository.findByIdClient(id)
                .orElseThrow(() -> new ClientNotFoundException(id));

        ///Probar la seguidilla desde Sale, a ver si sale por GlobalExceptionHandler
    }

    @Override
    public Optional<ClientDTO> findByEmail(String email) {
        return Optional.of(clientRepository.findByEmail(email)
                .map(ClientMapper::toDto)
                .orElseThrow(() -> new ClientNotFoundException("No existe cliente con ese email")));
    }

    @Override
    @Transactional(readOnly = true)
    public ClientDTO loginAutentification(LoginDTO login) {
        // Same error for unknown email and wrong password, so the login does not reveal which emails exist
        // shortcut: passwords are still compared in plain text, move to BCrypt when clients get tokens
        return clientRepository.findByEmail(login.getEmail())
                .filter(client -> client.getPassword().equals(login.getPassword()))
                .map(ClientMapper::toDto)
                .orElseThrow(InvalidCredentialsException::new);
    }


    @Override
    @Transactional
    public ClientDTO create(ClientRequestDTO request) {
        // shortcut: check-then-insert can race on two simultaneous sign-ups, add a unique index on email later
        if (clientRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new EmailAlreadyExistsException();
        }
        Client saved = clientRepository.save(ClientMapper.toEntity(request));
        return ClientMapper.toDto(saved);
    }

    @Override
    @Transactional
    public ClientDTO update(long id, ClientRequestDTO request) {
        Client client = findEntityOrThrow(id);
        clientRepository.findByEmail(request.getEmail())
                .filter(other -> !other.getIdClient().equals(id))
                .ifPresent(other -> { throw new EmailAlreadyExistsException(); });
        client.setFirstName(request.getFirstName());
        client.setSurname(request.getSurname());
        client.setEmail(request.getEmail());
        client.setPassword(request.getPassword());
        client.setCellPhone(request.getCellPhone());
        client.setAddress(request.getAddress());
        return ClientMapper.toDto(clientRepository.save(client));
    }

    @Override
    @Transactional
    public void delete(long id) {
        if (!clientRepository.existsById(id)) {
            throw new ClientNotFoundException(id);
        }
        clientRepository.deleteById(id);
    }

    private ClientDTO getClientOrThrow(long id) {
        return ClientMapper.toDto(findEntityOrThrow(id));
    }

    private Client findEntityOrThrow(long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new ClientNotFoundException(id));
    }
}
