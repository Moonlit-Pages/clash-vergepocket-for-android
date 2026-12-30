package io.github.moonlitpages.vergepocket.core

object TestFixtures {
    val SAMPLE_YAML = """
        mixed-port: 7890
        allow-lan: false
        mode: rule
        log-level: info
        ipv6: false
        dns:
          enable: true
          enhanced-mode: fake-ip
          nameserver:
            - 223.5.5.5
        proxies:
          - name: A
            type: ss
            server: a.example.com
            port: 443
            cipher: aes-256-gcm
            password: unit-test-password-a
          - name: B
            type: vmess
            server: b.example.com
            port: 443
            uuid: 11111111-1111-1111-1111-111111111111
            alterId: 0
            cipher: auto
        proxy-groups:
          - name: PROXY
            type: select
            proxies:
              - A
              - B
              - DIRECT
          - name: AUTO
            type: url-test
            proxies:
              - A
              - B
            url: https://www.gstatic.com/generate_204
            interval: 300
        rules:
          - DOMAIN-SUFFIX,example.com,PROXY
          - GEOIP,CN,DIRECT
          - MATCH,PROXY
    """.trimIndent()

    fun config(): ClashConfig = ClashConfig.parse(SAMPLE_YAML)
}
