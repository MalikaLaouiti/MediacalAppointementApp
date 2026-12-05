import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "returns doctor by id"

    request {
        method GET()
        urlPath("/doctors/1")
    }

    response {
        status 200
        headers {
            contentType(applicationJson())
        }
        body([
                id       : 1,
                name     : "Dr. Ahmed Ben Ali",
                specialty: "Cardiologie"
        ])
    }
}
