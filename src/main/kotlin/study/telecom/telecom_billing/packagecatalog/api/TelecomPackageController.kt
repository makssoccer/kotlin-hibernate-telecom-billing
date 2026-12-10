package study.telecom.telecom_billing.packagecatalog.api

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import study.telecom.telecom_billing.packagecatalog.api.dto.TelecomPackageRequest
import study.telecom.telecom_billing.packagecatalog.api.dto.TelecomPackageResponse
import study.telecom.telecom_billing.packagecatalog.application.TelecomPackageService
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType
import study.telecom.telecom_billing.support.web.dto.MessageResponse

@RestController
@RequestMapping("/api/telecom-packages")
class TelecomPackageController(private val packages: TelecomPackageService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: TelecomPackageRequest): TelecomPackageResponse =
        TelecomPackageMapper.toDto(packages.create(TelecomPackageMapper.toEntity(request)))

    @PutMapping("/{id}")
    fun update(@PathVariable("id") id: Long, @Valid @RequestBody request: TelecomPackageRequest): TelecomPackageResponse =
        TelecomPackageMapper.toDto(
            packages.update(
                id, request.title, request.monthlyFee,
                requiredDeviceType = request.requiredDeviceType?.let(DeviceType::parse)
            )
        )

    @GetMapping("/{id}")
    fun findById(@PathVariable("id") id: Long): TelecomPackageResponse =
        TelecomPackageMapper.toDto(packages.findById(id))

    @GetMapping
    fun findAll(): List<TelecomPackageResponse> = packages.findAll().map(TelecomPackageMapper::toDto)

    @DeleteMapping("/{id}")
    fun delete(@PathVariable("id") id: Long): MessageResponse =
        if (packages.delete(id)) MessageResponse("Пакет услуг удалён")
        else MessageResponse("Пакет услуг не найден")
}
