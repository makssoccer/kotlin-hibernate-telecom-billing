package study.telecom.warehouse.device.api

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import study.telecom.warehouse.device.api.dto.DeviceAvailabilityResponse
import study.telecom.warehouse.device.api.dto.DeviceRequest
import study.telecom.warehouse.device.api.dto.DeviceResponse
import study.telecom.warehouse.device.application.DeviceService

@RestController
@RequestMapping("/api/devices")
class DeviceController(private val devices: DeviceService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: DeviceRequest): DeviceResponse =
        DeviceMapper.toDto(devices.create(requireNotNull(request.serialNumber), parseDeviceType(request.type)))

    @GetMapping
    fun findAll(): List<DeviceResponse> = devices.findAll().map(DeviceMapper::toDto)

    @GetMapping("/availability")
    fun availability(@RequestParam(name = "type", required = false) type: String?): DeviceAvailabilityResponse {
        val deviceType = parseDeviceType(type)
        return DeviceAvailabilityResponse(deviceType, devices.countAvailable(deviceType))
    }

    @GetMapping("/{id}")
    fun findById(@PathVariable("id") id: Long): DeviceResponse = DeviceMapper.toDto(devices.findById(id))

    @PutMapping("/{id}")
    fun update(@PathVariable("id") id: Long, @Valid @RequestBody request: DeviceRequest): DeviceResponse =
        DeviceMapper.toDto(devices.update(id, requireNotNull(request.serialNumber), parseDeviceType(request.type)))

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable("id") id: Long) = devices.delete(id)
}
