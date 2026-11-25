package newfarma.empleado;

import jakarta.persistence.EntityNotFoundException;
import newfarma.empleado.dto.EmpleadoListRequest;
import newfarma.empleado.dto.EmpleadoListResponse;
import newfarma.model.Empleado;
import newfarma.model.Persona;
import newfarma.model.Usuario;
import newfarma.persona.PersonaRepositoryJPA;
import newfarma.usuario.UsuarioRepositoryJPA;
import newfarma.utils.BaseResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Optional;
@Service
@Transactional(readOnly = true)
public class EmpleadoService implements EmpleadoServiceI {
    private final EmpleadoRepository repository;
    private final EmpleadoRepositoryJPA repositoryJPA;
    private final PersonaRepositoryJPA personaRepositoryJPA;
    private final UsuarioRepositoryJPA usuarioRepositoryJPA;
    private final PasswordEncoder passwordEncoder;

    public EmpleadoService(EmpleadoRepository repository,
                           EmpleadoRepositoryJPA repositoryJPA,
                           PersonaRepositoryJPA personaRepositoryJPA,
                           UsuarioRepositoryJPA usuarioRepositoryJPA,
                           PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.repositoryJPA = repositoryJPA;
        this.personaRepositoryJPA = personaRepositoryJPA;
        this.usuarioRepositoryJPA = usuarioRepositoryJPA;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public EmpleadoListResponse list(EmpleadoListRequest params) {
        EmpleadoListResponse response;
        int page = params.getPage();
        int xpage = params.getXpage();
        int offset = (int) Math.ceil((page - 1) * xpage) + 1;
        params.setOffset(offset - 1);
        List<Empleado> l = (List<Empleado>) repository.list(params, "L");
        Long total = (Long) repository.list(params, "T");
        response = EmpleadoListResponse.builder()
                .page(Integer.valueOf(params.getPage().toString()))
                .total(total)
                .xpage(Integer.valueOf(params.getXpage().toString()))
                .list(l)
                .build();
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResponse save(Empleado empleado) {
        BaseResponse response;
        boolean isEdit = empleado.getIdempleado() != null && empleado.getIdempleado() > 0;

        if (isEdit) {
            Empleado empleadoExistente = repositoryJPA.findById(empleado.getIdempleado())
                    .orElseThrow(() -> new EntityNotFoundException("Empleado no encontrado con ID: " + empleado.getIdempleado()));

            // 1. Actualizar o asociar Persona
            if (empleado.getPersona() != null) {
                Persona pReq = empleado.getPersona();
                Persona pTarget = empleadoExistente.getPersona();
                if (pTarget != null) {
                    pTarget.setDni(pReq.getDni());
                    pTarget.setRuc(pReq.getRuc());
                    pTarget.setNombre(pReq.getNombre());
                    pTarget.setMaterno(pReq.getMaterno());
                    pTarget.setPaterno(pReq.getPaterno());
                    pTarget.setFechanacimiento(pReq.getFechanacimiento());
                    pTarget.setTelefono(pReq.getTelefono());
                    pTarget.setCorreo(pReq.getCorreo());
                    pTarget.setSexo(pReq.getSexo());
                    pTarget.setDireccion(pReq.getDireccion());
                    if (pReq.getTipoPersona() != null) {
                        pTarget.setTipoPersona(pReq.getTipoPersona());
                    }
                    personaRepositoryJPA.save(pTarget);
                } else {
                    if (pReq.getIdpersona() != null && pReq.getIdpersona() == 0) {
                        pReq.setIdpersona(null);
                    }
                    pTarget = personaRepositoryJPA.save(pReq);
                    empleadoExistente.setPersona(pTarget);
                }
            }

            // 2. Actualizar o asociar Usuario
            if (empleado.getUsuario() != null) {
                Usuario uReq = empleado.getUsuario();
                Usuario uTarget = empleadoExistente.getUsuario();
                if (uTarget != null) {
                    if (uReq.getNombreusuario() != null && !uReq.getNombreusuario().isBlank()) {
                        if (!uReq.getNombreusuario().equalsIgnoreCase(uTarget.getNombreusuario())
                                && usuarioRepositoryJPA.existsUsuarioByNombreusuario(uReq.getNombreusuario())) {
                            return BaseResponse.builder()
                                    .status(400)
                                    .code(String.valueOf(HttpStatus.BAD_REQUEST))
                                    .message("El nombre de usuario '" + uReq.getNombreusuario() + "' ya está en uso")
                                    .build();
                        }
                        uTarget.setNombreusuario(uReq.getNombreusuario());
                    }
                    if (uReq.getCargo() != null) {
                        uTarget.setCargo(uReq.getCargo());
                    }
                    if (uReq.getClave() != null && !uReq.getClave().isBlank()) {
                        String clave = uReq.getClave();
                        if (!clave.startsWith("$2a$") && !clave.startsWith("$2b$")) {
                            uTarget.setClave(passwordEncoder.encode(clave));
                        } else {
                            uTarget.setClave(clave);
                        }
                    }
                    usuarioRepositoryJPA.save(uTarget);
                } else {
                    if (uReq.getIdusuario() != null && uReq.getIdusuario() == 0) {
                        uReq.setIdusuario(null);
                    }
                    if (uReq.getFechacreacion() == null) {
                        uReq.setFechacreacion(new Date());
                    }
                    if (uReq.getClave() != null && !uReq.getClave().isBlank()) {
                        String clave = uReq.getClave();
                        if (!clave.startsWith("$2a$") && !clave.startsWith("$2b$")) {
                            uReq.setClave(passwordEncoder.encode(clave));
                        }
                    }
                    uTarget = usuarioRepositoryJPA.save(uReq);
                    empleadoExistente.setUsuario(uTarget);
                }
            }

            // 3. Actualizar Estado
            if (empleado.getEstado() != null) {
                empleadoExistente.setEstado(empleado.getEstado());
            }

            repositoryJPA.save(empleadoExistente);
            response = BaseResponse.builder().status(200).code(String.valueOf(HttpStatus.OK)).message("UPDATE SUCESSFULLY").build();
        } else {
            // CREAR NUEVO EMPLEADO
            // 1. Manejar Persona
            Persona personaGuardada = null;
            if (empleado.getPersona() != null) {
                Persona pReq = empleado.getPersona();
                if (pReq.getIdpersona() != null && pReq.getIdpersona() > 0) {
                    personaGuardada = personaRepositoryJPA.findById(pReq.getIdpersona()).orElse(null);
                }
                if (personaGuardada == null && pReq.getDni() != null && pReq.getDni() > 0) {
                    Optional<Persona> optP = personaRepositoryJPA.findByDni(pReq.getDni());
                    if (optP.isPresent()) {
                        personaGuardada = optP.get();
                        personaGuardada.setNombre(pReq.getNombre());
                        personaGuardada.setMaterno(pReq.getMaterno());
                        personaGuardada.setPaterno(pReq.getPaterno());
                        personaGuardada.setRuc(pReq.getRuc());
                        personaGuardada.setFechanacimiento(pReq.getFechanacimiento());
                        personaGuardada.setTelefono(pReq.getTelefono());
                        personaGuardada.setCorreo(pReq.getCorreo());
                        personaGuardada.setSexo(pReq.getSexo());
                        personaGuardada.setDireccion(pReq.getDireccion());
                        if (pReq.getTipoPersona() != null) {
                            personaGuardada.setTipoPersona(pReq.getTipoPersona());
                        }
                        personaGuardada = personaRepositoryJPA.save(personaGuardada);
                    }
                }
                if (personaGuardada == null) {
                    pReq.setIdpersona(null);
                    personaGuardada = personaRepositoryJPA.save(pReq);
                }
            }

            // 2. Manejar Usuario
            Usuario usuarioGuardado = null;
            if (empleado.getUsuario() != null) {
                Usuario uReq = empleado.getUsuario();
                if (uReq.getNombreusuario() != null && !uReq.getNombreusuario().isBlank()) {
                    if (usuarioRepositoryJPA.existsUsuarioByNombreusuario(uReq.getNombreusuario())) {
                        return BaseResponse.builder()
                                .status(400)
                                .code(String.valueOf(HttpStatus.BAD_REQUEST))
                                .message("El nombre de usuario '" + uReq.getNombreusuario() + "' ya existe")
                                .build();
                    }
                }
                uReq.setIdusuario(null);
                if (uReq.getFechacreacion() == null) {
                    uReq.setFechacreacion(new Date());
                }
                if (uReq.getClave() != null && !uReq.getClave().isBlank()) {
                    String clave = uReq.getClave();
                    if (!clave.startsWith("$2a$") && !clave.startsWith("$2b$")) {
                        uReq.setClave(passwordEncoder.encode(clave));
                    }
                }
                usuarioGuardado = usuarioRepositoryJPA.save(uReq);
            }

            // 3. Guardar Empleado
            empleado.setIdempleado(null);
            empleado.setPersona(personaGuardada);
            empleado.setUsuario(usuarioGuardado);
            repositoryJPA.save(empleado);

            response = BaseResponse.builder().status(200).code(String.valueOf(HttpStatus.OK)).message("SAVED SUCESSFULLY").build();
        }

        return response;
    }

    @Override
    public Optional<Empleado> getByUsuarioId(Long idusuario) {
        return repositoryJPA.findByUsuarioId(idusuario);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResponse eliminar(Long id) {
        BaseResponse response;
        Empleado empleado = repositoryJPA.findById(id).orElseThrow(EntityNotFoundException::new);
        if (empleado.getIdempleado() != null) {
            repositoryJPA.delete(empleado);
            response = BaseResponse.builder().status(200).code(String.valueOf(HttpStatus.OK)).message("DELETE SUCESSFULLY").build();
        } else {
            response = BaseResponse.builder().status(500).code(String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR)).message("NOT SUCESS").build();
        }
        return response;
    }
}
