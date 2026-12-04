package com.brunonegro.client_service.service;

import com.brunonegro.client_service.dto.ClientDTO;
import com.brunonegro.client_service.dto.ClientForSaleResponseDTO;
import com.brunonegro.client_service.dto.ClientRequestDTO;
import com.brunonegro.client_service.dto.LoginDTO;
import com.brunonegro.client_service.dto.LoginResponseDTO;
import com.brunonegro.client_service.exception.ClientNotFoundException;
import com.brunonegro.client_service.exception.EmailAlreadyExistsException;
import com.brunonegro.client_service.exception.InvalidCredentialsException;
import com.brunonegro.client_service.exception.InvalidPasswordException;
import com.brunonegro.client_service.mapper.ClientMapper;
import com.brunonegro.client_service.model.Client;
import com.brunonegro.client_service.repository.IClientRepository;
import com.brunonegro.client_service.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ClientService implements IClientService {

    @Autowired
    private IClientRepository clientRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtils jwtUtils;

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
    @Transactional
    public LoginResponseDTO loginAutentification(LoginDTO login) {
        // Same error for unknown email and wrong password, so the login does not reveal which emails exist
        Client client = clientRepository.findByEmail(login.getEmail())
                .filter(found -> passwordMatches(found, login.getPassword()))
                .orElseThrow(InvalidCredentialsException::new);

        // Subject "client-{id}" lets SecurityConfig tell a client apart from an auth-service user and match it to its own id
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                "client-" + client.getIdClient(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        return LoginResponseDTO.builder()
                .client(ClientMapper.toDto(client))
                .token(jwtUtils.tokenCreation(authentication))
                .build();
    }


    @Override
    @Transactional
    public ClientDTO create(ClientRequestDTO request) {
        // Unlike update, a new account needs a password (the DTO cannot require it: update treats blank as "keep")
        if (request.getPassword() == null || request.getPassword().isBlank()) {
            throw new InvalidPasswordException("La contraseña es obligatoria.");
        }
        requirePasswordLength(request.getPassword());
        if (clientRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new EmailAlreadyExistsException();
        }
        Client client = ClientMapper.toEntity(request);
        client.setPassword(passwordEncoder.encode(request.getPassword()));
        return ClientMapper.toDto(clientRepository.save(client));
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
        // A blank password means "keep the current one"
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            requirePasswordLength(request.getPassword());
            client.setPassword(passwordEncoder.encode(request.getPassword()));
        }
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

    // Same minimum as validateRegister in the frontend, enforced here too for direct API calls
    private void requirePasswordLength(String password) {
        if (password.length() < 8) {
            throw new InvalidPasswordException("La contraseña debe tener al menos 8 caracteres.");
        }
    }

    private boolean passwordMatches(Client client, String rawPassword) {
        String stored = client.getPassword();
        if (stored.startsWith("$2")) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        // shortcut: clients created before BCrypt still have a plain-text password; accept it once and re-hash it.
        // Remove this branch when no plain-text passwords are left in BN_clientes
        if (!stored.equals(rawPassword)) {
            return false;
        }
        client.setPassword(passwordEncoder.encode(rawPassword));
        clientRepository.save(client);
        return true;
    }

    private ClientDTO getClientOrThrow(long id) {
        return ClientMapper.toDto(findEntityOrThrow(id));
    }

    private Client findEntityOrThrow(long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new ClientNotFoundException(id));
    }
}
